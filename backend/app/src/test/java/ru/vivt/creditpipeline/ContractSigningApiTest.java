package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Договор, подпись, отказ и выдача: договор создаётся при одобрении, PDF содержит график,
 * отказ закрывает заявку, истечение срока закрывает её автоматически, аварийная выдача
 * доступна только сотруднику (тикет 07).
 */
class ContractSigningApiTest extends ApiIntegrationTest {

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
    void automaticApprovalCreatesContractWithDecisionTerms() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());

        var card = get("/api/v1/applications/" + applicationId, session.token());

        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("APPROVED");
        assertThat((String) JsonPath.read(card.body(), "$.approvalExpiresAt")).isNotBlank();
        String contractNumber = JsonPath.read(card.body(), "$.contract.contractNumber");
        assertThat(contractNumber).matches("ДК-\\d{4}-\\d{6}");
        assertThat(((Number) JsonPath.read(card.body(), "$.contract.amount")).doubleValue())
                .isEqualTo(450000.00);
        assertThat((Integer) JsonPath.read(card.body(), "$.contract.termMonths"))
                .isEqualTo(36);
        assertThat(((Number) JsonPath.read(card.body(), "$.contract.interestRate")).doubleValue())
                .isEqualTo(15.00);
        assertThat(((Number) JsonPath.read(card.body(), "$.contract.monthlyPayment")).doubleValue())
                .isPositive();
        assertThat((String) JsonPath.read(card.body(), "$.contract.firstPaymentDate"))
                .isNotBlank();
        assertThat((Object) JsonPath.read(card.body(), "$.contract.signedAt")).isNull();
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .contains("verifyIdentity", "decline", "downloadContract")
                .doesNotContain("sign");

        Map<String, Object> stored = jdbc.queryForMap(
                "select c.first_payment_date, c.monthly_payment, d.created_at::date as decision_date, "
                        + "d.approved_amount, d.approved_term_months "
                        + "from decision.credit_contracts c "
                        + "join decision.credit_decisions d on d.id = c.decision_id "
                        + "where c.application_id = ?",
                applicationId);
        LocalDate firstPayment = ((java.sql.Date) stored.get("first_payment_date")).toLocalDate();
        LocalDate decisionDate = ((java.sql.Date) stored.get("decision_date")).toLocalDate();
        assertThat(firstPayment).isEqualTo(decisionDate.plusMonths(1));
        assertThat((BigDecimal) stored.get("monthly_payment"))
                .isEqualByComparingTo(
                        JsonPath.read(card.body(), "$.contract.monthlyPayment").toString());
    }

    @Test
    void contractPdfIsGeneratedWithScheduleAndVisibleToOwnerAndOfficer() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());
        String contractNumber = JsonPath.read(
                get("/api/v1/applications/" + applicationId, session.token()).body(), "$.contract.contractNumber");

        HttpResponse<byte[]> pdf = getBytes("/api/v1/applications/" + applicationId + "/contract/pdf", session.token());

        assertThat(pdf.statusCode()).isEqualTo(200);
        assertThat(pdf.headers().firstValue("Content-Type").orElse("")).contains("application/pdf");
        assertThat(new String(pdf.body(), 0, 4)).isEqualTo("%PDF");
        String text = new PdfTextExtractor(new PdfReader(pdf.body())).getTextFromPage(1);
        assertThat(text).contains(contractNumber).contains("График платежей").contains("450 000,00");

        var officer = getBytes("/api/v1/applications/" + applicationId + "/contract/pdf", token("OFFICER"));
        assertThat(officer.statusCode()).isEqualTo(200);

        Session stranger = clientWithProfile();
        assertThat(getBytes("/api/v1/applications/" + applicationId + "/contract/pdf", stranger.token())
                        .statusCode())
                .isEqualTo(404);
    }

    @Test
    void signatureRequiresIdentityThenMarksContractAndWorkflowIssues() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());
        String contractNumber = JsonPath.read(
                get("/api/v1/applications/" + applicationId, session.token()).body(), "$.contract.contractNumber");
        confirmIdentity(applicationId, session.token());

        var signed = post("/api/v1/applications/" + applicationId + "/sign", session.token(), "");

        assertThat(signed.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(signed.body(), "$.contractNumber")).isEqualTo(contractNumber);
        assertThat((String) JsonPath.read(signed.body(), "$.signedAt")).isNotBlank();

        var card = get("/api/v1/applications/" + applicationId, session.token());
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("CONTRACT_SIGNED");
        assertThat((String) JsonPath.read(card.body(), "$.contract.signedAt")).isNotBlank();

        assertThat(pipelineActivities.advanceApproval(applicationId)).isEqualTo(ApprovalState.ISSUED);
        var issued = get("/api/v1/applications/" + applicationId, session.token());
        assertThat((String) JsonPath.read(issued.body(), "$.status")).isEqualTo("ISSUED");
        assertThat(JsonPath.<List<String>>read(issued.body(), "$.history[*].event"))
                .endsWith("sign", "issue");

        var repeated = post("/api/v1/applications/" + applicationId + "/sign", session.token(), "");
        assertThat(repeated.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(repeated.body(), "$.type")).isEqualTo("/errors/invalid-status-transition");
    }

    @Test
    void declineClosesTheOfferAndKeepsContractUnsigned() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());

        var declined = post(
                "/api/v1/applications/" + applicationId + "/decline",
                session.token(),
                "{\"reason\":\"Слишком высокая ставка\"}");

        assertThat(declined.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(declined.body(), "$.status")).isEqualTo("CANCELLED");
        var card = get("/api/v1/applications/" + applicationId, session.token());
        assertThat((String) JsonPath.read(card.body(), "$.contract.signedAt")).isNull();
        assertThat((String) JsonPath.read(card.body(), "$.history[-1].event")).isEqualTo("decline");
        assertThat((String) JsonPath.read(card.body(), "$.history[-1].comment")).isEqualTo("Слишком высокая ставка");
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .contains("downloadContract")
                .doesNotContain("sign", "decline");

        Map<String, Object> audit = jdbc.queryForMap(
                "select action, details->>'reason' as reason from audit.audit_log "
                        + "where entity_type = 'CreditApplication' and entity_id = ? order by id desc limit 1",
                applicationId);
        assertThat(audit.get("action")).isEqualTo("DECLINE");
        assertThat(audit.get("reason")).isEqualTo("Слишком высокая ставка");

        assertThat(pipelineActivities.advanceApproval(applicationId)).isEqualTo(ApprovalState.CANCELLED);
    }

    @Test
    void declineRejectsReasonLongerThanFiveHundredCharacters() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());
        String longReason = "я".repeat(501);

        var declined = post(
                "/api/v1/applications/" + applicationId + "/decline",
                session.token(),
                "{\"reason\":\"" + longReason + "\"}");

        assertThat(declined.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(declined.body(), "$.type")).isEqualTo("/errors/validation-failed");
        assertThat((String) JsonPath.read(
                        get("/api/v1/applications/" + applicationId, session.token())
                                .body(),
                        "$.status"))
                .isEqualTo("APPROVED");
    }

    @Test
    void signatureAfterExpiryExpiresTheOffer() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());
        expireOffer(applicationId);

        var signed = post("/api/v1/applications/" + applicationId + "/sign", session.token(), "");

        assertThat(signed.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(signed.body(), "$.type")).isEqualTo("/errors/offer-expired");
        assertExpired(applicationId, session.token());
    }

    @Test
    void declineAfterExpiryExpiresTheOffer() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());
        expireOffer(applicationId);

        var declined = post("/api/v1/applications/" + applicationId + "/decline", session.token(), "{}");

        assertThat(declined.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(declined.body(), "$.type")).isEqualTo("/errors/offer-expired");
        assertExpired(applicationId, session.token());
    }

    @Test
    void workflowTimerExpiresOverdueOffer() throws Exception {
        Session session = knownClient();
        long applicationId = submitWithPackage(session.token());
        expireOffer(applicationId);

        assertThat(pipelineActivities.advanceApproval(applicationId)).isEqualTo(ApprovalState.EXPIRED);
        assertExpired(applicationId, session.token());
        assertThat(pipelineActivities.advanceApproval(applicationId)).isEqualTo(ApprovalState.EXPIRED);
    }

    @Test
    void manualIssueIsAvailableToOfficerOnlyAfterSignature() throws Exception {
        Session session = knownClient();
        long approvedApplicationId = submitWithPackage(session.token());

        var officerOnApproved = post("/api/v1/applications/" + approvedApplicationId + "/issue", token("OFFICER"), "");
        assertThat(officerOnApproved.statusCode()).isEqualTo(409);

        confirmIdentity(approvedApplicationId, session.token());
        assertThat(post("/api/v1/applications/" + approvedApplicationId + "/sign", session.token(), "")
                        .statusCode())
                .isEqualTo(200);

        assertThat(post("/api/v1/applications/" + approvedApplicationId + "/issue", session.token(), "")
                        .statusCode())
                .isEqualTo(403);

        var issued = post("/api/v1/applications/" + approvedApplicationId + "/issue", token("OFFICER"), "");
        assertThat(issued.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(issued.body(), "$.status")).isEqualTo("ISSUED");
        assertThat((String) JsonPath.read(
                        get("/api/v1/applications/" + approvedApplicationId, session.token())
                                .body(),
                        "$.status"))
                .isEqualTo("ISSUED");

        var repeated = post("/api/v1/applications/" + approvedApplicationId + "/issue", token("OFFICER"), "");
        assertThat(repeated.statusCode()).isEqualTo(409);
    }

    private void assertExpired(long applicationId, String token) throws Exception {
        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("EXPIRED");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .contains("expireOffer");
        assertThat((String) JsonPath.read(card.body(), "$.contract.signedAt")).isNull();
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .doesNotContain("sign", "decline");
    }

    private void expireOffer(long applicationId) {
        jdbc.update(
                "update applications.credit_applications set approval_expires_at = ?, updated_at = ? where id = ?",
                OffsetDateTime.now().minusSeconds(1),
                OffsetDateTime.now().minusSeconds(1),
                applicationId);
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

    private Session knownClient() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "contract-" + subject + "@example.com";
        String token = token(subject, email, "CLIENT");
        clientWithProfile(token);
        long clientId = clientIdByEmail(email);

        long previousApplicationId = submitWithPackage(token);
        jdbc.update(
                "update applications.credit_applications set status = 'ISSUED', decided_at = ?, updated_at = ? "
                        + "where id = ?",
                OffsetDateTime.now().minusMonths(1),
                OffsetDateTime.now().minusMonths(1),
                previousApplicationId);
        jdbc.update(
                "update clients.clients set documents_verified_at = ?, documents_changed_at = null where id = ?",
                OffsetDateTime.now().minusMonths(1),
                clientId);
        return new Session(token);
    }

    private Session clientWithProfile() throws Exception {
        String token = token("CLIENT");
        clientWithProfile(token);
        return new Session(token);
    }

    private void clientWithProfile(String token) throws Exception {
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
    }

    private long submitWithPackage(String token) throws Exception {
        var created = post("/api/v1/applications", token, APPLICATION);
        assertThat(created.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        upload(token, applicationId, "PASSPORT");
        upload(token, applicationId, "INCOME_PROOF");
        upload(token, applicationId, "EMPLOYMENT_PROOF");
        var submitted = post("/api/v1/applications/" + applicationId + "/submit", token, "");
        assertThat(submitted.statusCode()).isEqualTo(202);
        runPipeline(applicationId);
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

    private long clientIdByEmail(String email) {
        return jdbc.queryForObject(
                "select c.id from clients.clients c join accounts.users u on u.id = c.user_id where u.email = ?",
                Long.class,
                email);
    }

    private record Session(String token) {}
}
