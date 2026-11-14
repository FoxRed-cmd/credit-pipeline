package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.vivt.creditpipeline.api.model.IdentityChallengeDto;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;
import tools.jackson.databind.ObjectMapper;

/**
 * Подтверждение личности перед подписанием: step-up по {@code auth_time}, код из SMS,
 * лимиты, истечение 5/15 минут и предусловие {@code sign} (тикет 20).
 */
class IdentityVerificationApiTest extends ApiIntegrationTest {

    private static final String APPLICATION = """
            { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
            """;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void challengeWithoutDebugCodeOmitsTheField() throws Exception {
        IdentityChallengeDto challenge = new IdentityChallengeDto(
                1L, "+7 *** 45-67", OffsetDateTime.now(), OffsetDateTime.now().plusSeconds(60), 5);

        assertThat(objectMapper.writeValueAsString(challenge)).doesNotContain("debugCode");
    }

    @Test
    void startRequiresFreshKeycloakLogin() throws Exception {
        ClientSession session = clientWithProfile();
        long applicationId = approvedApplication(session);

        var stale =
                post("/api/v1/applications/" + applicationId + "/identity-verification/start", staleToken(session), "");

        assertThat(stale.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(stale.body(), "$.type")).isEqualTo("/errors/reauthentication-required");
    }

    @Test
    void startRejectsDraftAndForeignApplication() throws Exception {
        ClientSession owner = clientWithProfile();
        ClientSession stranger = clientWithProfile();
        long draft = createDraft(owner);

        var draftStart = start(draft, owner.token());
        assertThat(draftStart.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(draftStart.body(), "$.type")).isEqualTo("/errors/invalid-status-transition");

        long approved = approvedApplication(owner);
        var foreign = start(approved, stranger.token());
        assertThat(foreign.statusCode()).isEqualTo(404);
    }

    @Test
    void codeIsSentMaskedConfirmationEnablesSigningAndIsSingleUse() throws Exception {
        ClientSession session = clientWithProfile();
        long applicationId = approvedApplication(session);

        var started = start(applicationId, session.token());
        assertThat(started.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(started.body(), "$.phoneMasked")).isEqualTo("+7 *** 45-67");
        assertThat((Integer) JsonPath.read(started.body(), "$.attemptsLeft")).isEqualTo(5);
        String code = JsonPath.read(started.body(), "$.debugCode");
        assertThat(code).matches("\\d{6}");

        var cardBefore = get("/api/v1/applications/" + applicationId, session.token());
        assertThat((List<String>) JsonPath.read(cardBefore.body(), "$.allowedOperations"))
                .contains("verifyIdentity")
                .doesNotContain("sign");

        String wrong = code.equals("000000") ? "111111" : "000000";
        var invalid = confirm(applicationId, session.token(), wrong);
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(invalid.body(), "$.type")).isEqualTo("/errors/otp-invalid");
        assertThat((Integer) JsonPath.read(invalid.body(), "$.attemptsLeft")).isEqualTo(4);
        assertAudit(applicationId, "IDENTITY_FAILED", "SMS");
        assertAudit(applicationId, "IDENTITY_CODE_SENT", "SMS");
        assertThat(jdbc.queryForObject(
                        "select attempts from identity_verification.identity_verifications "
                                + "where application_id = ? order by id desc limit 1",
                        Integer.class,
                        applicationId))
                .isEqualTo(1);

        var confirmed = confirm(applicationId, session.token(), code);
        assertThat(confirmed.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(confirmed.body(), "$.channel")).isEqualTo("SMS");
        assertThat((String) JsonPath.read(confirmed.body(), "$.phoneMasked")).isEqualTo("+7 *** 45-67");
        assertThat((String) JsonPath.read(confirmed.body(), "$.validUntil")).isNotBlank();
        assertAudit(applicationId, "IDENTITY_CONFIRMED", "SMS");

        var cardAfter = get("/api/v1/applications/" + applicationId, session.token());
        assertThat((String) JsonPath.read(cardAfter.body(), "$.identityVerification.channel"))
                .isEqualTo("SMS");
        assertThat((List<String>) JsonPath.read(cardAfter.body(), "$.allowedOperations"))
                .contains("sign")
                .doesNotContain("verifyIdentity");

        var signed = post("/api/v1/applications/" + applicationId + "/sign", session.token(), "");
        assertThat(signed.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(signed.body(), "$.contractNumber")).startsWith("ДК-");
        assertThat((String) JsonPath.read(
                        get("/api/v1/applications/" + applicationId, session.token())
                                .body(),
                        "$.status"))
                .isEqualTo("CONTRACT_SIGNED");

        var secondConfirm = confirm(applicationId, session.token(), code);
        assertThat(secondConfirm.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(secondConfirm.body(), "$.type")).isEqualTo("/errors/otp-invalid");
        assertThat((Integer) JsonPath.read(secondConfirm.body(), "$.attemptsLeft"))
                .isZero();
    }

    @Test
    void fiveWrongAttemptsExhaustTheCode() throws Exception {
        ClientSession session = clientWithProfile();
        long applicationId = approvedApplication(session);
        String code = JsonPath.read(start(applicationId, session.token()).body(), "$.debugCode");
        String wrong = code.equals("000000") ? "111111" : "000000";

        for (int attempt = 4; attempt >= 0; attempt--) {
            var invalid = confirm(applicationId, session.token(), wrong);
            assertThat(invalid.statusCode()).isEqualTo(400);
            assertThat((Integer) JsonPath.read(invalid.body(), "$.attemptsLeft"))
                    .isEqualTo(attempt);
        }

        var exhausted = confirm(applicationId, session.token(), code);
        assertThat(exhausted.statusCode()).isEqualTo(429);
        assertThat((String) JsonPath.read(exhausted.body(), "$.type")).isEqualTo("/errors/otp-rate-limited");
        assertThat(jdbc.queryForObject(
                        "select count(*) from audit.audit_log where entity_type = 'CreditApplication' "
                                + "and entity_id = ? and action = 'IDENTITY_FAILED'",
                        Integer.class,
                        applicationId))
                .isEqualTo(5);
    }

    @Test
    void signatureWithinFifteenMinutesDoesNotNeedAnotherLogin() throws Exception {
        ClientSession session = clientWithProfile();
        long applicationId = approvedApplication(session);
        String code = JsonPath.read(start(applicationId, session.token()).body(), "$.debugCode");
        assertThat(confirm(applicationId, session.token(), code).statusCode()).isEqualTo(200);

        var signed = post("/api/v1/applications/" + applicationId + "/sign", staleToken(session), "");

        assertThat(signed.statusCode()).isEqualTo(200);
    }

    @Test
    void signWithoutConfirmationIsRejected() throws Exception {
        ClientSession session = clientWithProfile();
        long applicationId = approvedApplication(session);

        var signed = post("/api/v1/applications/" + applicationId + "/sign", session.token(), "");

        assertThat(signed.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(signed.body(), "$.type")).isEqualTo("/errors/identity-verification-required");
    }

    @Test
    void resendAndSendWindowLimitsReturnRateLimited() throws Exception {
        ClientSession session = clientWithProfile();
        long applicationId = approvedApplication(session);

        assertThat(start(applicationId, session.token()).statusCode()).isEqualTo(200);
        var tooSoon = start(applicationId, session.token());
        assertThat(tooSoon.statusCode()).isEqualTo(429);
        assertThat((String) JsonPath.read(tooSoon.body(), "$.type")).isEqualTo("/errors/otp-rate-limited");

        makeLastCodeOldEnoughForResend(applicationId);
        for (int attempt = 2; attempt <= 5; attempt++) {
            assertThat(start(applicationId, session.token()).statusCode()).isEqualTo(200);
            makeLastCodeOldEnoughForResend(applicationId);
        }

        var sixth = start(applicationId, session.token());
        assertThat(sixth.statusCode()).isEqualTo(429);
        assertThat((String) JsonPath.read(sixth.body(), "$.type")).isEqualTo("/errors/otp-rate-limited");
    }

    @Test
    void fiveMinuteCodeAndFifteenMinuteVerificationExpire() throws Exception {
        ClientSession session = clientWithProfile();
        long applicationId = approvedApplication(session);
        String code = JsonPath.read(start(applicationId, session.token()).body(), "$.debugCode");

        jdbc.update(
                "update identity_verification.identity_verifications "
                        + "set expires_at = ? where application_id = ? and status = 'PENDING'",
                OffsetDateTime.now().minusSeconds(1),
                applicationId);

        var expired = confirm(applicationId, session.token(), code);
        assertThat(expired.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(expired.body(), "$.type")).isEqualTo("/errors/otp-invalid");

        makeLastCodeOldEnoughForResend(applicationId);
        String freshCode = JsonPath.read(start(applicationId, session.token()).body(), "$.debugCode");
        assertThat(confirm(applicationId, session.token(), freshCode).statusCode())
                .isEqualTo(200);
        jdbc.update(
                "update identity_verification.identity_verifications "
                        + "set valid_until = ? where application_id = ? and status = 'CONFIRMED'",
                OffsetDateTime.now().minusSeconds(1),
                applicationId);

        var signed = post("/api/v1/applications/" + applicationId + "/sign", session.token(), "");
        assertThat(signed.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(signed.body(), "$.type")).isEqualTo("/errors/identity-verification-required");
        assertThat((List<String>) JsonPath.read(
                        get("/api/v1/applications/" + applicationId, session.token())
                                .body(),
                        "$.allowedOperations"))
                .contains("verifyIdentity")
                .doesNotContain("sign");
    }

    private ClientSession clientWithProfile() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "identity-" + subject + "@example.com";
        String token = token(subject, email, "CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        return new ClientSession(subject, email, token);
    }

    private long createDraft(ClientSession session) throws Exception {
        var created = post("/api/v1/applications", session.token(), APPLICATION);
        assertThat(created.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(created.body(), "$.id")).longValue();
    }

    private long approvedApplication(ClientSession session) throws Exception {
        long id = createDraft(session);
        OffsetDateTime now = OffsetDateTime.now();
        jdbc.update(
                "update applications.credit_applications "
                        + "set status = 'APPROVED', current_score = 700, current_pdn = 25.00, "
                        + "current_rate = 18.50, monthly_payment = 16300.00, decided_at = ?, "
                        + "approval_expires_at = ?, updated_at = ? where id = ?",
                now,
                now.plusDays(14),
                now,
                id);
        return id;
    }

    private HttpResponse<String> start(long applicationId, String token) throws Exception {
        return post("/api/v1/applications/" + applicationId + "/identity-verification/start", token, "");
    }

    private HttpResponse<String> confirm(long applicationId, String token, String code) throws Exception {
        return post(
                "/api/v1/applications/" + applicationId + "/identity-verification/confirm",
                token,
                "{\"code\":\"" + code + "\"}");
    }

    private void makeLastCodeOldEnoughForResend(long applicationId) {
        jdbc.update(
                "update identity_verification.identity_verifications set sent_at = ? "
                        + "where id = (select max(id) from identity_verification.identity_verifications "
                        + "where application_id = ?)",
                OffsetDateTime.now().minusMinutes(2),
                applicationId);
    }

    private void assertAudit(long applicationId, String action, String channel) {
        var audit = jdbc.queryForMap(
                "select details->>'channel' as channel, details->>'ip' as ip "
                        + "from audit.audit_log where entity_type = 'CreditApplication' "
                        + "and entity_id = ? and action = ? order by id desc limit 1",
                applicationId,
                action);
        assertThat(audit.get("channel")).isEqualTo(channel);
        assertThat((String) audit.get("ip")).isNotBlank();
    }

    private record ClientSession(UUID subject, String email, String token) {}

    private String staleToken(ClientSession session) throws Exception {
        return token(
                session.subject(),
                session.email(),
                "CLIENT",
                Instant.now().minusSeconds(301),
                Instant.now().plusSeconds(300));
    }
}
