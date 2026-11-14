package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import com.jayway.jsonpath.JsonPath;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.vivt.creditpipeline.applications.api.event.DocumentsRequestedEvent;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;
import ru.vivt.creditpipeline.notifications.usecase.port.in.DispatchDeliveries;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Почтовый outbox (тикет 09): доставка пишется в транзакции уведомления, SMTP-сбой даёт
 * {@code FAILED} с ошибкой и паузой, ручной повтор из админки возвращает письмо в очередь,
 * а следующая отправка делает его {@code SENT}. Шедуллер в тестах выключен и дёргается вручную.
 */
class EmailOutboxApiTest extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private DispatchDeliveries dispatchDeliveries;

    @Autowired
    private NotificationDeliveryRepository deliveryRepository;

    @Autowired
    private CreateNotification createNotification;

    @MockitoBean
    private JavaMailSender mailSender;

    @BeforeEach
    void prepareMailSender() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
    }

    /**
     * Все API-тесты делят одну схему, а их уведомления оставляют в outbox готовые к отправке
     * строки. Диспетчер берёт только {@code batch-size} самых старых, поэтому доставка этого
     * класса могла не попасть в пачку. На время теста уводим чужие строки в будущее: due
     * остаются только те, что создал сам тест.
     */
    @BeforeEach
    void deferDeliveriesLeftByOtherTests() {
        jdbc.update("update notifications.notification_deliveries "
                + "set next_attempt_at = now() + interval '1 day' "
                + "where status in ('PENDING', 'FAILED') and next_attempt_at <= now()");
    }

    @Test
    void deliveryIsWrittenWithNotificationAndDisappearsOnRollback() throws Exception {
        long userId = userId(token("CLIENT"));
        long applicationId = ThreadLocalRandom.current().nextLong(1_000_000, 2_000_000);

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            createNotification.create(new CreateNotificationCommand(
                    userId,
                    applicationId,
                    NotificationType.DOCUMENTS_REQUESTED,
                    "Нужны документы",
                    "Загрузите паспорт."));
            status.setRollbackOnly();
        });

        assertThat(notificationsOf(applicationId)).isZero();
        assertThat(deliveriesOf(applicationId)).isZero();
    }

    @Test
    void committedNotificationQueuesSinglePendingEmailDelivery() throws Exception {
        long userId = userId(token("CLIENT"));
        long applicationId = ThreadLocalRandom.current().nextLong(2_000_000, 3_000_000);

        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> events.publishEvent(
                        new DocumentsRequestedEvent(applicationId, userId, "КЗ-2026-000002", List.of("PASSPORT"))));

        Map<String, Object> delivery = jdbc.queryForMap(
                "select d.channel, d.status, d.attempts, d.sent_at, d.last_error "
                        + "from notifications.notification_deliveries d "
                        + "join notifications.notifications n on n.id = d.notification_id "
                        + "where n.application_id = ?",
                applicationId);
        assertThat(delivery)
                .containsEntry("channel", "EMAIL")
                .containsEntry("status", "PENDING")
                .containsEntry("sent_at", null)
                .containsEntry("last_error", null);
        assertThat(((Number) delivery.get("attempts")).intValue()).isZero();
    }

    @Test
    void failedSmtpBecomesFailedAndAdminRetrySendsIt() throws Exception {
        String client = token("CLIENT");
        long userId = userId(client);
        long applicationId = ThreadLocalRandom.current().nextLong(3_000_000, 4_000_000);
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> events.publishEvent(
                        new DocumentsRequestedEvent(applicationId, userId, "КЗ-2026-000003", List.of("PASSPORT"))));
        long notificationId = jdbc.queryForObject(
                "select max(id) from notifications.notifications where application_id = ?", Long.class, applicationId);

        doThrow(new MailSendException("SMTP недоступен")).when(mailSender).send(any(MimeMessage.class));

        assertThat(dispatchDeliveries.dispatchBatch()).isZero();

        String admin = adminToken();
        var failedPage = get("/api/v1/admin/deliveries?page=0&size=100", admin);
        assertThat(failedPage.statusCode()).isEqualTo(200);
        Map<String, Object> failed = deliveryOf(failedPage.body(), notificationId);
        assertThat(failed)
                .containsEntry("status", "FAILED")
                .containsEntry("attempts", 1)
                .containsEntry("notificationType", "DOCUMENTS_REQUESTED")
                .containsEntry(
                        "recipientEmail",
                        jdbc.queryForObject("select email from accounts.users where id = ?", String.class, userId));
        assertThat((String) failed.get("lastError")).contains("SMTP недоступен");

        long deliveryId = ((Number) failed.get("id")).longValue();
        var retried = post("/api/v1/admin/deliveries/" + deliveryId + "/retry", admin, "");
        assertThat(retried.statusCode()).isEqualTo(202);
        assertThat((String) JsonPath.read(retried.body(), "$.status")).isEqualTo("PENDING");
        assertThat((String) JsonPath.read(retried.body(), "$.notificationType")).isEqualTo("DOCUMENTS_REQUESTED");
        assertThat((String) JsonPath.read(retried.body(), "$.recipientEmail"))
                .isEqualTo(jdbc.queryForObject("select email from accounts.users where id = ?", String.class, userId));
        assertThat(jdbc.queryForObject(
                        "select attempts from notifications.notification_deliveries where id = ?",
                        Integer.class,
                        deliveryId))
                .isZero();

        doNothing().when(mailSender).send(any(MimeMessage.class));

        assertThat(dispatchDeliveries.dispatchBatch()).isGreaterThanOrEqualTo(1);

        Map<String, Object> sent = deliveryOf(
                get("/api/v1/admin/deliveries?page=0&size=100", admin).body(), notificationId);
        assertThat(sent).containsEntry("status", "SENT");
        assertThat((Object) sent.get("sentAt")).isNotNull();
    }

    @Test
    void deliveriesAreVisibleToAdminOnlyAndRetryOfSentIsRejected() throws Exception {
        String client = token("CLIENT");
        assertThat(get("/api/v1/admin/deliveries", client).statusCode()).isEqualTo(403);
        assertThat(get("/api/v1/admin/deliveries", token("OFFICER")).statusCode())
                .isEqualTo(403);
        assertThat(post("/api/v1/admin/deliveries/999999999/retry", client, "").statusCode())
                .isEqualTo(403);

        String admin = adminToken();
        assertThat(post("/api/v1/admin/deliveries/999999999/retry", admin, "").statusCode())
                .isEqualTo(404);

        long userId = userId(client);
        long applicationId = ThreadLocalRandom.current().nextLong(4_000_000, 5_000_000);
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> events.publishEvent(
                        new DocumentsRequestedEvent(applicationId, userId, "КЗ-2026-000004", List.of("PASSPORT"))));
        doNothing().when(mailSender).send(any(MimeMessage.class));
        assertThat(dispatchDeliveries.dispatchBatch()).isGreaterThanOrEqualTo(1);

        long deliveryId = jdbc.queryForObject(
                "select d.id from notifications.notification_deliveries d "
                        + "join notifications.notifications n on n.id = d.notification_id "
                        + "where n.application_id = ?",
                Long.class,
                applicationId);
        var retry = post("/api/v1/admin/deliveries/" + deliveryId + "/retry", admin, "");

        assertThat(retry.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(retry.body(), "$.type")).isEqualTo("/errors/delivery-not-retryable");
    }

    @Test
    void adminPageFiltersByStatus() throws Exception {
        long userId = userId(token("CLIENT"));
        long failedApplication = queueNotification(userId, 9_000_000, 9_999_999);
        long deadApplication = queueNotification(userId, 10_000_000, 10_999_999);
        long failedNotification = notificationIdOf(failedApplication);
        long deadNotification = notificationIdOf(deadApplication);
        jdbc.update(
                "update notifications.notification_deliveries set status = 'FAILED', attempts = 2, "
                        + "last_error = 'SMTP timeout', next_attempt_at = now() + interval '5 minutes' "
                        + "where notification_id = ?",
                failedNotification);
        jdbc.update(
                "update notifications.notification_deliveries set status = 'DEAD', attempts = 6, "
                        + "last_error = 'SMTP timeout' where notification_id = ?",
                deadNotification);

        String admin = adminToken();
        var failedPage = get("/api/v1/admin/deliveries?size=100&status=FAILED", admin);
        var deadPage = get("/api/v1/admin/deliveries?size=100&status=DEAD", admin);

        assertThat(failedPage.statusCode()).isEqualTo(200);
        assertThat((List<String>) JsonPath.read(failedPage.body(), "$.content[*].status"))
                .isNotEmpty()
                .containsOnly("FAILED");
        assertThat(notificationIdsOn(failedPage.body()))
                .contains(failedNotification)
                .doesNotContain(deadNotification);
        assertThat(deadPage.statusCode()).isEqualTo(200);
        assertThat((List<String>) JsonPath.read(deadPage.body(), "$.content[*].status"))
                .isNotEmpty()
                .containsOnly("DEAD");
        assertThat(notificationIdsOn(deadPage.body()))
                .contains(deadNotification)
                .doesNotContain(failedNotification);
        Map<String, Object> failed = deliveryOf(failedPage.body(), failedNotification);
        assertThat(failed).containsEntry("attempts", 2).containsEntry("lastError", "SMTP timeout");
    }

    @Test
    void dueBatchTakesFailedWithElapsedPauseButSkipsSentAndFutureRows() throws Exception {
        long userId = userId(token("CLIENT"));
        long failedApplication = queueNotification(userId, 5_000_000, 5_999_999);
        long sentApplication = queueNotification(userId, 6_000_000, 6_999_999);
        long futureApplication = queueNotification(userId, 7_000_000, 7_999_999);
        jdbc.update(
                "update notifications.notification_deliveries set status = 'FAILED', attempts = 1, "
                        + "next_attempt_at = now() - interval '1 minute', last_error = 'SMTP недоступен' "
                        + "where notification_id = (select id from notifications.notifications where application_id = ?)",
                failedApplication);
        jdbc.update(
                "update notifications.notification_deliveries set status = 'SENT', sent_at = now() "
                        + "where notification_id = (select id from notifications.notifications where application_id = ?)",
                sentApplication);
        jdbc.update(
                "update notifications.notification_deliveries set next_attempt_at = now() + interval '1 hour' "
                        + "where notification_id = (select id from notifications.notifications where application_id = ?)",
                futureApplication);

        List<Long> due = new TransactionTemplate(transactionManager)
                .execute(status -> deliveryRepository.lockDueBatch(OffsetDateTime.now(), 1000).stream()
                        .map(delivery -> delivery.notificationId())
                        .toList());

        assertThat(due)
                .contains(notificationIdOf(failedApplication))
                .doesNotContain(notificationIdOf(sentApplication), notificationIdOf(futureApplication));
    }

    @Test
    void deliveryLockedByAnotherPassIsSkippedInsteadOfSentTwice() throws Exception {
        long userId = userId(token("CLIENT"));
        long applicationId = queueNotification(userId, 8_000_000, 8_999_999);
        long notificationId = notificationIdOf(applicationId);
        long deliveryId = deliveryIdOf(notificationId);

        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService secondPass = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> seesLockedDelivery = secondPass.submit(() -> {
                assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
                Boolean seen = new TransactionTemplate(transactionManager)
                        .execute(status -> deliveryRepository.lockDueBatch(OffsetDateTime.now(), 1000).stream()
                                .anyMatch(delivery -> delivery.id() == deliveryId));
                release.countDown();
                return seen;
            });

            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                List<Long> firstPass = deliveryRepository.lockDueBatch(OffsetDateTime.now(), 1000).stream()
                        .map(delivery -> delivery.id())
                        .toList();
                assertThat(firstPass).contains(deliveryId);
                locked.countDown();
                assertThat(awaitQuietly(release)).isTrue();
            });

            assertThat(seesLockedDelivery.get(10, TimeUnit.SECONDS)).isFalse();
        } finally {
            secondPass.shutdownNow();
        }
    }

    private static boolean awaitQuietly(CountDownLatch latch) {
        try {
            return latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    private long queueNotification(long userId, int applicationIdFrom, int applicationIdTo) {
        long applicationId = ThreadLocalRandom.current().nextLong(applicationIdFrom, applicationIdTo);
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> events.publishEvent(new DocumentsRequestedEvent(
                        applicationId, userId, "КЗ-2026-%06d".formatted(applicationId), List.of("PASSPORT"))));
        return applicationId;
    }

    private long notificationIdOf(long applicationId) {
        return jdbc.queryForObject(
                "select max(id) from notifications.notifications where application_id = ?", Long.class, applicationId);
    }

    private long deliveryIdOf(long notificationId) {
        return jdbc.queryForObject(
                "select id from notifications.notification_deliveries where notification_id = ?",
                Long.class,
                notificationId);
    }

    private Map<String, Object> deliveryOf(String pageBody, long notificationId) {
        List<Map<String, Object>> content = JsonPath.read(pageBody, "$.content");
        return content.stream()
                .filter(item -> ((Number) item.get("notificationId")).longValue() == notificationId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Доставка уведомления %d не найдена".formatted(notificationId)));
    }

    private static List<Long> notificationIdsOn(String pageBody) {
        List<Map<String, Object>> content = JsonPath.read(pageBody, "$.content");
        return content.stream()
                .map(item -> ((Number) item.get("notificationId")).longValue())
                .toList();
    }

    private long userId(String token) throws Exception {
        return ((Number) JsonPath.read(get("/api/v1/me", token).body(), "$.id")).longValue();
    }

    private String adminToken() throws Exception {
        return token(UUID.randomUUID(), "admin-" + UUID.randomUUID() + "@example.com", "ADMIN");
    }

    private Integer notificationsOf(long applicationId) {
        return jdbc.queryForObject(
                "select count(*) from notifications.notifications where application_id = ?",
                Integer.class,
                applicationId);
    }

    private Integer deliveriesOf(long applicationId) {
        return jdbc.queryForObject(
                "select count(*) from notifications.notification_deliveries d "
                        + "join notifications.notifications n on n.id = d.notification_id "
                        + "where n.application_id = ?",
                Integer.class,
                applicationId);
    }
}
