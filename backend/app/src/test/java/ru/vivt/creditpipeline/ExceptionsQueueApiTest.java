package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Очередь исключений и рабочее место специалиста (тикет 10): состав очереди, запрос
 * документов, пересчёт скоринга, ручное решение и переход к автоматическому одобрению
 * следующей заявки клиента.
 */
class ExceptionsQueueApiTest extends ApiIntegrationTest {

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

    @Test
    void registryFiltersByStatusesPeriodClientNameAndDecisionMode() throws Exception {
        Session first = newClient();
        Session second = newClient();
        assertThat(put(
                                "/api/v1/me/profile",
                                second.token(),
                                clientProfileJson(nextPassportNumber()).replace("Блинов", "Фёдоров"))
                        .statusCode())
                .isEqualTo(200);
        long underReview = submitWithPackage(first);
        long needsDocuments = submitWithPackage(second, false);
        long decided = submitWithPackage(second);
        String officer = token("OFFICER");
        assertThat(post("/api/v1/applications/" + decided + "/decision", officer, """
                        {
                          "decision": "APPROVED",
                          "reason": "Документы проверены, доход подтверждён",
                          "approvedAmount": 450000.00,
                          "approvedTermMonths": 36
                        }
                        """)
                        .statusCode())
                .isEqualTo(200);

        List<Integer> byStatuses = ids("/api/v1/applications?scope=all&size=100&status=UNDER_REVIEW,NEEDS_DOCUMENTS");
        assertThat(byStatuses).contains((int) underReview, (int) needsDocuments).doesNotContain((int) decided);
        var scored = get("/api/v1/applications?scope=all&size=100&status=UNDER_REVIEW", token("OFFICER"));
        assertThat((Number) JsonPath.read(scored.body(), "$.content[0].pdn")).isNotNull();

        List<Integer> bySurname = ids("/api/v1/applications?scope=all&size=100&clientName=Фёдор");
        assertThat(bySurname).contains((int) needsDocuments, (int) decided).doesNotContain((int) underReview);

        String today = LocalDate.now(ZoneOffset.UTC).toString();
        String tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1).toString();
        List<Integer> byPeriod = ids("/api/v1/applications?scope=all&size=100&createdFrom="
                + LocalDate.now(ZoneOffset.UTC).minusDays(1) + "&createdTo=" + today);
        assertThat(byPeriod).contains((int) underReview, (int) needsDocuments, (int) decided);
        assertThat(ids("/api/v1/applications?scope=all&size=100&createdFrom=" + tomorrow))
                .isEmpty();

        List<Integer> manual = ids("/api/v1/applications?scope=all&size=100&mode=MANUAL");
        assertThat(manual).contains((int) decided).doesNotContain((int) underReview, (int) needsDocuments);
        assertThat(ids("/api/v1/applications?scope=all&size=100&mode=AUTO")).doesNotContain((int) decided);
    }

    @Test
    void queueContainsOnlyExceptionsWhileFullRegistryShowsTerminalStatuses() throws Exception {
        Session first = newClient();
        Session second = newClient();
        Session third = newClient();
        Session fourth = newClient();
        long underReview = submitWithPackage(first);
        long waitingForDocuments = submitWithPackage(second, false);
        long cancelled = submitWithPackage(third);
        long expired = submitWithPackage(fourth);
        forceStatus(cancelled, "CANCELLED");
        forceStatus(expired, "EXPIRED");
        String officer = token("OFFICER");

        var queue = get("/api/v1/applications?size=100", officer);
        assertThat(queue.statusCode()).isEqualTo(200);
        List<Integer> queueIds = JsonPath.read(queue.body(), "$.content[*].id");
        assertThat(queueIds).contains((int) underReview, (int) waitingForDocuments);
        assertThat(queueIds).doesNotContain((int) cancelled, (int) expired);
        List<String> queueStatuses = JsonPath.read(queue.body(), "$.content[*].status");
        assertThat(queueStatuses).containsOnly("UNDER_REVIEW", "NEEDS_DOCUMENTS");

        var registry = get("/api/v1/applications?scope=all&size=100", officer);
        List<Integer> registryIds = JsonPath.read(registry.body(), "$.content[*].id");
        assertThat(registryIds).contains((int) underReview, (int) waitingForDocuments, (int) cancelled, (int) expired);
    }

    @Test
    void technicalFailureEscalatesToReviewAndRecordsTheReason() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client);
        forceStatus(applicationId, "SCORING");
        String reason = "Технический сбой шага runScoring: заявка переведена в очередь исключений";

        pipelineActivities.escalate(applicationId, "runScoring");
        // Повтор активности после коммита идемпотентен и не добавляет вторую историю.
        pipelineActivities.escalate(applicationId, "runScoring");

        var card = get("/api/v1/applications/" + applicationId, token("OFFICER"));
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("UNDER_REVIEW");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("escalate");
        assertThat((String) JsonPath.read(card.body(), "$.history[-1].comment")).isEqualTo(reason);
        assertThat((String) JsonPath.read(card.body(), "$.history[-1].changedBy"))
                .isNull();
        assertThat(jdbc.queryForObject(
                        "select count(*) from applications.application_status_history "
                                + "where application_id = ? and event = 'escalate'",
                        Integer.class,
                        applicationId))
                .isEqualTo(1);

        var audit = jdbc.queryForMap(
                "select actor_id, action, details->>'reason' as reason, details->>'actor' as actor "
                        + "from audit.audit_log where entity_type = 'CreditApplication' and entity_id = ? "
                        + "and action = 'STATUS_CHANGE' order by id desc limit 1",
                applicationId);
        assertThat(audit.get("actor_id")).isNull();
        assertThat(audit.get("action")).isEqualTo("STATUS_CHANGE");
        assertThat(audit.get("actor")).isEqualTo("система");
        assertThat(audit.get("reason")).isEqualTo(reason);

        // Офицер пересчитал скоринг: шаг повторился через реальный REST, а не сигнал.
        var rerun = post("/api/v1/applications/" + applicationId + "/scoring", token("OFFICER"), "");
        assertThat(rerun.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(rerun.body(), "$.recommendation")).isEqualTo("MANUAL_REVIEW");
        var reread = get("/api/v1/applications/" + applicationId, token("OFFICER"));
        assertThat((String) JsonPath.read(reread.body(), "$.status")).isEqualTo("UNDER_REVIEW");
        assertThat(JsonPath.<List<String>>read(reread.body(), "$.history[*].event"))
                .endsWith("escalate", "rerunScoring", "referToOfficer");
    }

    @Test
    void requestDocumentsMovesExceptionToNeedsDocumentsAndNotifiesClient() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client);
        String officerEmail = "officer-" + UUID.randomUUID() + "@example.com";
        String officer = token(UUID.randomUUID(), officerEmail, "OFFICER");

        var card = get("/api/v1/applications/" + applicationId, officer);
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .contains("requestDocuments", "scoring", "decision");

        var requested = post("/api/v1/applications/" + applicationId + "/request-documents", officer, """
                { "comment": "Нужен оригинал справки о доходах", "documentTypes": ["INCOME_PROOF"] }
                """);

        assertThat(requested.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(requested.body(), "$.status")).isEqualTo("NEEDS_DOCUMENTS");
        var updated = get("/api/v1/applications/" + applicationId, officer);
        assertThat(JsonPath.<List<String>>read(updated.body(), "$.history[*].event"))
                .endsWith("requestDocuments");
        assertThat((String) JsonPath.read(updated.body(), "$.history[-1].comment"))
                .isEqualTo("Нужен оригинал справки о доходах");
        assertThat((String) JsonPath.read(updated.body(), "$.history[-1].changedBy"))
                .isEqualTo(officerEmail);
        assertThat((List<String>) JsonPath.read(updated.body(), "$.allowedOperations"))
                .doesNotContain("requestDocuments", "scoring", "decision");
        Integer notifications = jdbc.queryForObject(
                "select count(*) from notifications.notifications where application_id = ? and type = ?",
                Integer.class,
                applicationId,
                "DOCUMENTS_REQUESTED");
        assertThat(notifications).isEqualTo(1);

        assertThat(post("/api/v1/applications/" + applicationId + "/request-documents", officer, """
                        { "comment": "Ещё раз", "documentTypes": ["PASSPORT"] }
                        """)
                        .statusCode())
                .isEqualTo(409);
        assertThat(post("/api/v1/applications/" + applicationId + "/request-documents", client.token(), """
                        { "comment": "Сам себе", "documentTypes": ["PASSPORT"] }
                        """)
                        .statusCode())
                .isEqualTo(403);

        long submitted = draftSubmittedWithoutPipeline(client);
        assertThat(post("/api/v1/applications/" + submitted + "/request-documents", officer, """
                        { "comment": "Рано", "documentTypes": ["PASSPORT"] }
                        """)
                        .statusCode())
                .isEqualTo(409);
    }

    @Test
    void rerunScoringRecalculatesForReviewAndIsRejectedOutsideIt() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client);
        String officer = token("OFFICER");
        int before = scoringRuns(applicationId);

        var rerun = post("/api/v1/applications/" + applicationId + "/scoring", officer, "");

        assertThat(rerun.statusCode()).isEqualTo(200);
        assertThat((Integer) JsonPath.read(rerun.body(), "$.score")).isBetween(0, 1000);
        assertThat((String) JsonPath.read(rerun.body(), "$.recommendation")).isEqualTo("MANUAL_REVIEW");
        assertThat(scoringRuns(applicationId)).isEqualTo(before + 1);
        var card = get("/api/v1/applications/" + applicationId, officer);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("UNDER_REVIEW");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("rerunScoring", "referToOfficer");
        assertThat((Integer) JsonPath.read(card.body(), "$.latestScoring.score"))
                .isEqualTo((Integer) JsonPath.read(rerun.body(), "$.score"));
        assertThat((String) JsonPath.read(card.body(), "$.latestScoring.recommendation"))
                .isEqualTo("MANUAL_REVIEW");

        long submitted = draftSubmittedWithoutPipeline(client);
        assertThat(post("/api/v1/applications/" + submitted + "/scoring", officer, "")
                        .statusCode())
                .isEqualTo(409);
        assertThat(post("/api/v1/applications/" + applicationId + "/scoring", client.token(), "")
                        .statusCode())
                .isEqualTo(403);
    }

    @Test
    void manualApprovalRecordsManualDecisionAndVerifiesDocuments() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client);
        String officerEmail = "decider-" + UUID.randomUUID() + "@example.com";
        String officer = token(UUID.randomUUID(), officerEmail, "OFFICER");

        var beforeDecision = get("/api/v1/applications/" + applicationId, officer);
        assertThat((Object) JsonPath.read(beforeDecision.body(), "$.client.documentsVerifiedAt"))
                .isNull();

        var decided = post("/api/v1/applications/" + applicationId + "/decision", officer, """
                {
                  "decision": "APPROVED",
                  "reason": "Доход подтверждён, документы проверены",
                  "approvedAmount": 400000.00,
                  "approvedTermMonths": 24
                }
                """);

        assertThat(decided.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(decided.body(), "$.decision")).isEqualTo("APPROVED");
        assertThat((String) JsonPath.read(decided.body(), "$.mode")).isEqualTo("MANUAL");
        assertThat((String) JsonPath.read(decided.body(), "$.decidedBy")).isEqualTo(officerEmail);
        assertThat(((Number) JsonPath.read(decided.body(), "$.approvedAmount")).doubleValue())
                .isEqualTo(400000.00);
        assertThat((Integer) JsonPath.read(decided.body(), "$.approvedTermMonths"))
                .isEqualTo(24);
        assertThat((Number) JsonPath.read(decided.body(), "$.interestRate")).isNotNull();

        var card = get("/api/v1/applications/" + applicationId, officer);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("APPROVED");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("approve");
        assertThat((String) JsonPath.read(card.body(), "$.decision.mode")).isEqualTo("MANUAL");
        assertThat((String) JsonPath.read(card.body(), "$.decision.reason"))
                .isEqualTo("Доход подтверждён, документы проверены");
        assertThat((String) JsonPath.read(card.body(), "$.contract.contractNumber"))
                .isNotBlank();
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .contains("downloadContract")
                .doesNotContain("decision");
        assertThat((Object) JsonPath.read(card.body(), "$.client.documentsVerifiedAt"))
                .isNotNull();

        var decision = jdbc.queryForMap(
                "select decision, mode, decided_by, reason, approved_amount, approved_term_months "
                        + "from decision.credit_decisions where application_id = ?",
                applicationId);
        assertThat(decision.get("decision")).isEqualTo("APPROVED");
        assertThat(decision.get("mode")).isEqualTo("MANUAL");
        assertThat(decision.get("decided_by")).isEqualTo(officerId(officerEmail));
        assertThat(decision.get("reason")).isEqualTo("Доход подтверждён, документы проверены");
        assertThat((BigDecimal) decision.get("approved_amount")).isEqualByComparingTo("400000.00");
        assertThat(((Number) decision.get("approved_term_months")).intValue()).isEqualTo(24);
        assertThat(jdbc.queryForObject(
                        "select documents_verified_at from clients.clients where id = ?",
                        OffsetDateTime.class,
                        clientId(client.email())))
                .isNotNull();

        var audit = jdbc.queryForMap(
                "select actor_id, action, details->>'mode' as mode from audit.audit_log "
                        + "where entity_type = 'CreditApplication' and entity_id = ? and action = 'DECISION' "
                        + "order by id desc limit 1",
                applicationId);
        assertThat(audit.get("actor_id")).isEqualTo(officerId(officerEmail));
        assertThat(audit.get("mode")).isEqualTo("MANUAL");

        assertThat(post("/api/v1/applications/" + applicationId + "/decision", officer, """
                        {
                          "decision": "APPROVED",
                          "reason": "Повторное решение",
                          "approvedAmount": 400000.00,
                          "approvedTermMonths": 24
                        }
                        """)
                        .statusCode())
                .isEqualTo(409);
        assertThat(post("/api/v1/applications/" + applicationId + "/decision", client.token(), """
                        {
                          "decision": "APPROVED",
                          "reason": "Клиент сам",
                          "approvedAmount": 400000.00,
                          "approvedTermMonths": 24
                        }
                        """)
                        .statusCode())
                .isEqualTo(403);
    }

    @Test
    void manualRejectionClosesExceptionWithoutContractButVerifiesDocuments() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client);
        String officer = token("OFFICER");

        var decided = post("/api/v1/applications/" + applicationId + "/decision", officer, """
                { "decision": "REJECTED", "reason": "Недостаточно подтверждённого дохода" }
                """);

        assertThat(decided.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(decided.body(), "$.mode")).isEqualTo("MANUAL");
        var card = get("/api/v1/applications/" + applicationId, officer);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("REJECTED");
        assertThat((Object) JsonPath.read(card.body(), "$.contract")).isNull();
        // Ручное решение проверяет документы независимо от исхода (ADR 0024).
        assertThat((Object) JsonPath.read(card.body(), "$.client.documentsVerifiedAt"))
                .isNotNull();
        assertThat((String) JsonPath.read(card.body(), "$.decision.reason"))
                .isEqualTo("Недостаточно подтверждённого дохода");
        assertThat(jdbc.queryForObject(
                        "select documents_verified_at from clients.clients where id = ?",
                        OffsetDateTime.class,
                        clientId(client.email())))
                .isNotNull();
    }

    @Test
    void approvalWithoutTermsIsAValidationError() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client);
        String officer = token("OFFICER");

        var response = post("/api/v1/applications/" + applicationId + "/decision", officer, """
                { "decision": "APPROVED", "reason": "Без условий" }
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/validation-failed");
        assertThat(JsonPath.<List<String>>read(response.body(), "$.errors[*].field"))
                .contains("approvedAmount", "approvedTermMonths");
    }

    @Test
    void cardHidesScoringFromClientButShowsDecision() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client);
        String officer = token("OFFICER");
        assertThat(post("/api/v1/applications/" + applicationId + "/decision", officer, """
                        { "decision": "REJECTED", "reason": "Отказ по правилам банка" }
                        """)
                        .statusCode())
                .isEqualTo(200);

        var clientCard = get("/api/v1/applications/" + applicationId, client.token());
        assertThat((Object) JsonPath.read(clientCard.body(), "$.latestScoring")).isNull();
        assertThat((String) JsonPath.read(clientCard.body(), "$.decision.decision"))
                .isEqualTo("REJECTED");

        var officerCard = get("/api/v1/applications/" + applicationId, officer);
        assertThat((Integer) JsonPath.read(officerCard.body(), "$.latestScoring.score"))
                .isNotNull();
        assertThat((String) JsonPath.read(officerCard.body(), "$.latestScoring.recommendation"))
                .isEqualTo("MANUAL_REVIEW");
    }

    @Test
    void firstManualApprovalMakesTheNextApplicationAutomatic() throws Exception {
        Session client = newClient();
        long first = submitWithPackage(client);
        String officer = token("OFFICER");

        assertThat(post("/api/v1/applications/" + first + "/decision", officer, """
                        {
                          "decision": "APPROVED",
                          "reason": "Пакет проверен впервые, условия приемлемы",
                          "approvedAmount": 450000.00,
                          "approvedTermMonths": 36
                        }
                        """)
                        .statusCode())
                .isEqualTo(200);

        confirmIdentity(first, client.token());
        assertThat(post("/api/v1/applications/" + first + "/sign", client.token(), "")
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + first + "/issue", officer, "").statusCode())
                .isEqualTo(200);

        long second = submitWithPackage(client);

        var card = get("/api/v1/applications/" + second, client.token());
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("APPROVED");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("approveAutomatically");
        var decision = jdbc.queryForMap(
                "select decision, mode, decided_by from decision.credit_decisions where application_id = ?", second);
        assertThat(decision.get("decision")).isEqualTo("APPROVED");
        assertThat(decision.get("mode")).isEqualTo("AUTO");
        assertThat(decision.get("decided_by")).isNull();
        assertThat(decisionMode(first)).isEqualTo("MANUAL");
        assertThat(decisionMode(second)).isEqualTo("AUTO");
        assertThat(ids("/api/v1/applications?scope=all&size=100&mode=AUTO"))
                .contains((int) second)
                .doesNotContain((int) first);
    }

    private record Session(String token, String email) {}

    private Session newClient() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "exceptions-" + subject + "@example.com";
        String token = token(subject, email, "CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        return new Session(token, email);
    }

    private long submitWithPackage(Session client) throws Exception {
        return submitWithPackage(client, true);
    }

    /** Неполный пакет оставляет заявку в {@code NEEDS_DOCUMENTS} — тоже очередь исключений. */
    private long submitWithPackage(Session client, boolean fullPackage) throws Exception {
        long applicationId = createWithProfile(client);
        upload(client.token(), applicationId, "PASSPORT");
        if (fullPackage) {
            upload(client.token(), applicationId, "INCOME_PROOF");
            upload(client.token(), applicationId, "EMPLOYMENT_PROOF");
        }
        var submitted = submitWithDocuments(client.token(), applicationId);
        assertThat(submitted.statusCode()).isEqualTo(202);
        runPipeline(applicationId);
        return applicationId;
    }

    private long draftSubmittedWithoutPipeline(Session client) throws Exception {
        long applicationId = createWithProfile(client);
        assertThat(submitWithDocuments(client.token(), applicationId).statusCode())
                .isEqualTo(202);
        return applicationId;
    }

    private long createWithProfile(Session client) throws Exception {
        var created = post("/api/v1/applications", client.token(), APPLICATION);
        assertThat(created.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client.token(), BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        return applicationId;
    }

    private void upload(String token, long applicationId, String docType) throws Exception {
        var response = postMultipart(
                "/api/v1/applications/" + applicationId + "/documents",
                token,
                docType,
                docType.toLowerCase() + ".pdf",
                "application/pdf",
                ("%PDF-1.7\n" + docType).getBytes(StandardCharsets.UTF_8));
        assertThat(response.statusCode()).isEqualTo(201);
    }

    private void forceStatus(long applicationId, String status) {
        OffsetDateTime at = OffsetDateTime.now().minusMinutes(1);
        jdbc.update(
                "update applications.credit_applications set status = ?, updated_at = ? where id = ?",
                status,
                at,
                applicationId);
    }

    private int scoringRuns(long applicationId) {
        return jdbc.queryForObject(
                "select count(*) from scoring.scoring_runs where application_id = ?", Integer.class, applicationId);
    }

    private List<Integer> ids(String path) throws Exception {
        var response = get(path, token("OFFICER"));
        assertThat(response.statusCode()).isEqualTo(200);
        return JsonPath.read(response.body(), "$.content[*].id");
    }

    private String decisionMode(long applicationId) {
        return jdbc.queryForObject(
                "select decision_mode from applications.credit_applications where id = ?", String.class, applicationId);
    }

    private long clientId(String email) {
        return jdbc.queryForObject(
                "select c.id from clients.clients c join accounts.users u on u.id = c.user_id where u.email = ?",
                Long.class,
                email);
    }

    private Long officerId(String email) {
        return jdbc.queryForObject("select id from accounts.users where email = ?", Long.class, email);
    }

    private void confirmIdentity(long applicationId, String token) throws Exception {
        var started = post("/api/v1/applications/" + applicationId + "/identity-verification/start", token, "");
        assertThat(started.statusCode()).isEqualTo(200);
        String code = JsonPath.read(started.body(), "$.debugCode");
        assertThat(post(
                                "/api/v1/applications/" + applicationId + "/identity-verification/confirm",
                                token,
                                "{\"code\":\"" + code + "\"}")
                        .statusCode())
                .isEqualTo(200);
    }
}
