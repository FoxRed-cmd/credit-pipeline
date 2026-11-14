package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.applications.usecase.port.in.ResolveApproval;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Гонка переходов из {@code APPROVED}: таймер истечения и подпись клиента приходят
 * одновременно. Версия строки заявки пропускает ровно один переход, проигравшая
 * транзакция откатывается вместе со строкой истории, аудитом и подписью договора
 * (ADR 0018 §4, тикет 25).
 *
 * <p>Порядок задаётся вручную: поток таймера держит транзакцию открытой, пока подпись
 * не упрётся в блокировку строки, поэтому конфликт версий детерминирован. Часы
 * подменяются, чтобы обе транзакции видели один и тот же срок одобрения по-разному.
 */
class ConcurrentTransitionApiTest extends ApiIntegrationTest {

    private static final String APPLICATION = """
            { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
            """;

    private static final String BORROWER_PROFILE = """
            {
              "monthlyIncome": 85000.00,
              "incomeConfirmation": "CERTIFICATE",
              "employmentType": "PERMANENT",
              "employmentStartDate": "2021-03-01",
              "existingMonthlyPayments": 12000.00
            }
            """;

    @Autowired
    private ResolveApproval resolveApproval;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MutableClock clock;

    private final ExecutorService workers = Executors.newCachedThreadPool();

    @AfterEach
    void stopWorkers() {
        workers.shutdownNow();
        clock.reset();
    }

    @Test
    void expiryRaceAppliesOnlyTheTimerTransition() throws Exception {
        String token = token("CLIENT");
        long applicationId = approvedApplication(token);
        confirmIdentity(applicationId, token);

        Instant base = Instant.now();
        OffsetDateTime deadline = OffsetDateTime.ofInstant(base.plusSeconds(60), ZoneOffset.UTC);
        jdbc.update(
                "update applications.credit_applications set approval_expires_at = ? where id = ?",
                deadline,
                applicationId);
        clock.set(deadline.plusMinutes(1));

        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        CountDownLatch expired = new CountDownLatch(1);
        Future<ApprovalState> timer = workers.submit(() -> transactions.execute(status -> {
            ApprovalState state = resolveApproval.resolve(applicationId);
            expired.countDown();
            // Держим строку заблокированной, пока подпись читает её и ждёт коммита.
            sleep(2_000);
            return state;
        }));
        assertThat(expired.await(10, TimeUnit.SECONDS)).isTrue();

        // Подпись приходит до дедлайна, но читает ещё не закоммиченную версию строки.
        clock.set(deadline.minusSeconds(30));
        HttpResponse<String> signed = post("/api/v1/applications/" + applicationId + "/sign", token, "");

        assertThat(timer.get(10, TimeUnit.SECONDS)).isEqualTo(ApprovalState.EXPIRED);

        assertThat(signed.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(signed.body(), "$.type")).isEqualTo("/errors/concurrent-modification");

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("EXPIRED");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .contains("expireOffer")
                .doesNotContain("sign");
        assertThat(transactionCount(applicationId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select count(*) from applications.application_status_history "
                                + "where application_id = ? and event = 'expireOffer'",
                        Integer.class,
                        applicationId))
                .isEqualTo(1);
        // Проигравшая подпись откатила и договор: заявка не может быть подписана без перехода.
        assertThat(jdbc.queryForObject(
                        "select signed_at from decision.credit_contracts where application_id = ?",
                        OffsetDateTime.class,
                        applicationId))
                .isNull();
        List<Map<String, Object>> audit = jdbc.queryForList(
                "select action from audit.audit_log where entity_type = 'CreditApplication' "
                        + "and entity_id = ? and action in ('SIGN', 'EXPIRE')",
                applicationId);
        assertThat(audit).hasSize(1);
        assertThat(audit.get(0)).containsEntry("action", "EXPIRE");
    }

    @Test
    void doubleSubmitAppliesOneTransition() throws Exception {
        String token = token("CLIENT");
        long applicationId = draftWithBorrowerProfile(token);

        CyclicBarrier start = new CyclicBarrier(2);
        Future<HttpResponse<String>> first = workers.submit(() -> submitTogether(start, applicationId, token));
        Future<HttpResponse<String>> second = workers.submit(() -> submitTogether(start, applicationId, token));

        assertThat(List.of(
                        first.get(10, TimeUnit.SECONDS).statusCode(),
                        second.get(10, TimeUnit.SECONDS).statusCode()))
                .containsExactlyInAnyOrder(202, 409);
        assertThat(jdbc.queryForObject(
                        "select count(*) from applications.application_status_history "
                                + "where application_id = ? and event = 'submit'",
                        Integer.class,
                        applicationId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select count(*) from applications.application_status_history "
                                + "where application_id = ? and from_status = 'DRAFT' and to_status = 'SUBMITTED'",
                        Integer.class,
                        applicationId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select status from applications.credit_applications where id = ?",
                        String.class,
                        applicationId))
                .isEqualTo("SUBMITTED");
    }

    private HttpResponse<String> submitTogether(CyclicBarrier start, long applicationId, String token)
            throws Exception {
        start.await(10, TimeUnit.SECONDS);
        return post("/api/v1/applications/" + applicationId + "/submit", token, "");
    }

    /** Число переходов из {@code APPROVED}: посторонние события гонки не считаются. */
    private int transactionCount(long applicationId) {
        return jdbc.queryForObject(
                "select count(*) from applications.application_status_history "
                        + "where application_id = ? and event in ('sign', 'expireOffer')",
                Integer.class,
                applicationId);
    }

    private long approvedApplication(String token) throws Exception {
        long applicationId = draftWithBorrowerProfile(token);
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", token, "")
                        .statusCode())
                .isEqualTo(202);
        approveApplication(applicationId);
        return applicationId;
    }

    private long draftWithBorrowerProfile(String token) throws Exception {
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        var created = post("/api/v1/applications", token, APPLICATION);
        assertThat(created.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        return applicationId;
    }

    private void confirmIdentity(long applicationId, String token) throws Exception {
        var started = post("/api/v1/applications/" + applicationId + "/identity-verification/start", token, "");
        assertThat(started.statusCode()).isEqualTo(200);
        String code = JsonPath.read(started.body(), "$.debugCode");
        var confirmed = post(
                "/api/v1/applications/" + applicationId + "/identity-verification/confirm",
                token,
                "{\"code\":\"" + code + "\"}");
        assertThat(confirmed.statusCode()).isEqualTo(200);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ожидание прервано", exception);
        }
    }

    @TestConfiguration
    static class ClockConfiguration {

        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }

    /** Часы, которые тест двигает к дедлайну одобрения и за него. */
    static final class MutableClock extends Clock {

        private volatile Instant instant = Instant.now();

        void set(Instant value) {
            instant = value;
        }

        void set(OffsetDateTime value) {
            instant = value.toInstant();
        }

        void reset() {
            instant = Instant.now();
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
