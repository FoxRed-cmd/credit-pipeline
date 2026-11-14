package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Скоринг и автоматическое решение: новый клиент уходит специалисту, известный с
 * актуальными документами одобряется, недопустимая нагрузка отклоняется (тикет 06).
 */
class ScoringDecisionApiTest extends ApiIntegrationTest {

    private static final String APPLICATION = """
            { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
            """;

    private static final String LARGE_APPLICATION = """
            { "amount": 5000000.00, "termMonths": 84, "purpose": "Покупка автомобиля" }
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
    private JdbcTemplate jdbc;

    @Test
    void newClientIsScoredAndReferredToOfficer() throws Exception {
        String token = clientToken();
        long applicationId = submitWithPackage(token, APPLICATION, BORROWER_PROFILE);

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("UNDER_REVIEW");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("startScoring", "referToOfficer");
        assertThat((String) JsonPath.read(card.body(), "$.history[-1].comment")).contains("новый клиент");

        var scoring = jdbc.queryForMap(
                "select score, pdn, monthly_payment, created_by, "
                        + "bureau_summary->>'currentDelinquency' as current_delinquency "
                        + "from scoring.scoring_runs where application_id = ?",
                applicationId);
        assertThat(((Number) scoring.get("score")).intValue()).isBetween(600, 1000);
        assertThat((Number) scoring.get("pdn")).isNotNull();
        assertThat((Number) scoring.get("monthly_payment")).isNotNull();
        assertThat(scoring.get("created_by")).isNull();
        assertThat(scoring.get("current_delinquency")).isEqualTo("false");

        var snapshot = jdbc.queryForMap(
                "select current_score, current_pdn, current_rate, monthly_payment "
                        + "from applications.credit_applications where id = ?",
                applicationId);
        assertThat(snapshot.get("current_score")).isNotNull();
        assertThat((Number) snapshot.get("current_rate")).isNotNull();
        assertThat((Number) snapshot.get("monthly_payment")).isNotNull();
    }

    @Test
    void knownClientWithCurrentDocumentsIsApprovedAutomatically() throws Exception {
        String email = "known-" + UUID.randomUUID() + "@example.com";
        String token = token(UUID.randomUUID(), email, "CLIENT");
        createProfile(token);
        long clientId = clientIdByEmail(email);

        long previousApplicationId = submitWithPackage(token, APPLICATION, BORROWER_PROFILE);
        jdbc.update(
                "update applications.credit_applications "
                        + "set status = 'ISSUED', decided_at = ?, updated_at = ? where id = ?",
                OffsetDateTime.now().minusMonths(1),
                OffsetDateTime.now().minusMonths(1),
                previousApplicationId);
        jdbc.update(
                "update clients.clients set documents_verified_at = ? where id = ?",
                OffsetDateTime.now().minusMonths(1),
                clientId);

        long applicationId = submitWithPackage(token, APPLICATION, BORROWER_PROFILE);

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("APPROVED");
        assertThat((String) JsonPath.read(card.body(), "$.approvalExpiresAt")).isNotBlank();
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("approveAutomatically");

        var decision = jdbc.queryForMap(
                "select decision, mode, decided_by, interest_rate, approved_amount, approved_term_months "
                        + "from decision.credit_decisions where application_id = ?",
                applicationId);
        assertThat(decision.get("decision")).isEqualTo("APPROVED");
        assertThat(decision.get("mode")).isEqualTo("AUTO");
        assertThat(decision.get("decided_by")).isNull();
        assertThat((BigDecimal) decision.get("interest_rate")).isEqualByComparingTo("15.00");
        assertThat((BigDecimal) decision.get("approved_amount")).isEqualByComparingTo("450000.00");
        assertThat(((Number) decision.get("approved_term_months")).intValue()).isEqualTo(36);

        var audit = jdbc.queryForMap(
                "select actor_id, action, details->>'recommendation' as recommendation "
                        + "from audit.audit_log where action = 'DECISION' "
                        + "and entity_type = 'CreditApplication' and entity_id = ?",
                applicationId);
        assertThat(audit.get("actor_id")).isNull();
        assertThat(audit.get("action")).isEqualTo("DECISION");
        assertThat(audit.get("recommendation")).isEqualTo("AUTO_APPROVE");
    }

    @Test
    void recentBankRejectionPreventsAutoApproval() throws Exception {
        String email = "rejected-" + UUID.randomUUID() + "@example.com";
        String token = token(UUID.randomUUID(), email, "CLIENT");
        createProfile(token);
        long clientId = clientIdByEmail(email);

        long previousApplicationId = submitWithPackage(token, APPLICATION, BORROWER_PROFILE);
        forceStatus(previousApplicationId, "ISSUED", OffsetDateTime.now().minusMonths(1));
        jdbc.update(
                "update clients.clients set documents_verified_at = ? where id = ?",
                OffsetDateTime.now().minusMonths(1),
                clientId);
        jdbc.update(
                "insert into applications.credit_applications "
                        + "(number, client_id, amount, term_months, purpose, status, decided_at, created_at, updated_at) "
                        + "values (?, ?, 100000, 12, 'Проверка отказа', 'REJECTED', ?, ?, ?)",
                "КЗ-2026-%06d".formatted(System.nanoTime() % 1_000_000),
                clientId,
                OffsetDateTime.now().minusDays(1),
                OffsetDateTime.now().minusDays(1),
                OffsetDateTime.now().minusDays(1));

        long applicationId = submitWithPackage(token, APPLICATION, BORROWER_PROFILE);

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("UNDER_REVIEW");
        assertThat((String) JsonPath.read(card.body(), "$.history[-1].comment")).contains("отказ банка");
        assertThat(jdbc.queryForObject(
                        "select count(*) from decision.credit_decisions where application_id = ?",
                        Integer.class,
                        applicationId))
                .isZero();

        var audit = jdbc.queryForMap(
                "select details->>'actor' as actor, details->>'recommendation' as recommendation "
                        + "from audit.audit_log where action = 'DECISION' "
                        + "and entity_type = 'CreditApplication' and entity_id = ?",
                applicationId);
        assertThat(audit.get("actor")).isEqualTo("система");
        assertThat(audit.get("recommendation")).isEqualTo("MANUAL_REVIEW");
    }

    @Test
    void excessiveDebtLoadIsRejectedAutomatically() throws Exception {
        String token = clientToken();
        long applicationId = submitWithPackage(token, LARGE_APPLICATION, """
                {
                  "monthlyIncome": 10000.00,
                  "incomeConfirmation": "DECLARED",
                  "employmentType": "SELF_EMPLOYED",
                  "employmentStartDate": "2024-01-01",
                  "existingMonthlyPayments": 0
                }
                """);

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("REJECTED");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("rejectAutomatically");

        var decision = jdbc.queryForMap(
                "select decision, mode, decided_by, reason from decision.credit_decisions where application_id = ?",
                applicationId);
        assertThat(decision.get("decision")).isEqualTo("REJECTED");
        assertThat(decision.get("mode")).isEqualTo("AUTO");
        assertThat(decision.get("decided_by")).isNull();
        assertThat((String) decision.get("reason")).contains("ПДН");
    }

    private String clientToken() throws Exception {
        String token = token("CLIENT");
        createProfile(token);
        return token;
    }

    private void createProfile(String token) throws Exception {
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
    }

    private long submitWithPackage(String token, String applicationJson, String borrowerProfile) throws Exception {
        var created = post("/api/v1/applications", token, applicationJson);
        assertThat(created.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, borrowerProfile)
                        .statusCode())
                .isEqualTo(200);
        upload(token, applicationId, "PASSPORT", "passport.pdf");
        upload(token, applicationId, "INCOME_PROOF", "income.pdf");
        upload(token, applicationId, "EMPLOYMENT_PROOF", "employment.pdf");

        var submitted = post("/api/v1/applications/" + applicationId + "/submit", token, "");
        assertThat(submitted.statusCode()).isEqualTo(202);
        assertThat((String) JsonPath.read(submitted.body(), "$.status")).isEqualTo("SUBMITTED");
        runPipeline(applicationId);
        return applicationId;
    }

    private void upload(String token, long applicationId, String docType, String fileName) throws Exception {
        var response = postMultipart(
                "/api/v1/applications/" + applicationId + "/documents",
                token,
                docType,
                fileName,
                "application/pdf",
                ("%PDF-1.7\n" + docType).getBytes(StandardCharsets.UTF_8));
        assertThat(response.statusCode()).isEqualTo(201);
    }

    private void forceStatus(long applicationId, String status, OffsetDateTime at) {
        jdbc.update(
                "update applications.credit_applications set status = ?, decided_at = ?, updated_at = ? where id = ?",
                status,
                at,
                at,
                applicationId);
    }

    private long clientIdByEmail(String email) {
        return jdbc.queryForObject(
                "select c.id from clients.clients c join accounts.users u on u.id = c.user_id where u.email = ?",
                Long.class,
                email);
    }
}
