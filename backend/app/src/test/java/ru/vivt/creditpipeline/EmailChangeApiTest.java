package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jayway.jsonpath.JsonPath;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.vivt.creditpipeline.accounts.api.error.KeycloakUnavailableException;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.notifications.usecase.port.in.DispatchTransactionalEmails;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Смена почты (ADR 0023): step-up, письмо со ссылкой на новый адрес, одноразовое подтверждение
 * без входа, обновление Keycloak и зеркала, письмо на прежний адрес. Ссылка подтверждения — не
 * «Уведомление»: в {@code notifications.notifications} строк не появляется.
 */
class EmailChangeApiTest extends ApiIntegrationTest {

    @MockitoBean
    private IdentityAdmin identityAdmin;

    @MockitoBean
    private JavaMailSender mailSender;

    @Autowired
    private DispatchTransactionalEmails dispatchTransactionalEmails;

    @BeforeEach
    void prepareMailSender() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void staleLoginAsksForStepUpAndQueuesNothing() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = uniqueEmail("stale");
        String newEmail = uniqueEmail("stale-new");
        String stale = token(
                subject,
                email,
                "CLIENT",
                Instant.now().minusSeconds(301),
                Instant.now().plusSeconds(300));

        var response = requestChange(stale, newEmail);

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/reauthentication-required");
        assertThat(pendingFor(newEmail)).isZero();
        assertThat(lettersTo(newEmail)).isZero();
    }

    @Test
    void requestQueuesLetterToNewAddressAndMeShowsPendingChange() throws Exception {
        UUID subject = UUID.randomUUID();
        String oldEmail = uniqueEmail("pending-old");
        String client = token(subject, oldEmail, "CLIENT");
        String newEmail = uniqueEmail("new");
        long userId = userId(client);

        var response = requestChange(client, newEmail);

        assertThat(response.statusCode()).isEqualTo(202);
        assertThat((String) JsonPath.read(response.body(), "$.newEmail")).isEqualTo(newEmail);
        assertThat((String) JsonPath.read(response.body(), "$.expiresAt")).isNotBlank();
        assertThat((String) JsonPath.read(response.body(), "$.requestedAt")).isNotBlank();

        var pending = jdbc.queryForMap(
                "select new_email, token_hash, expires_at, used_at, created_at "
                        + "from accounts.pending_email_changes where user_id = ? and used_at is null",
                userId);
        assertThat(pending).containsEntry("new_email", newEmail).containsEntry("used_at", null);
        String tokenHash = (String) pending.get("token_hash");
        assertThat(tokenHash).matches("[0-9a-f]{64}");
        assertThat(expiresAt(pending)).isAfter(OffsetDateTime.now().plusHours(23));

        String parameters = confirmationParameters(newEmail);
        String token = JsonPath.read(parameters, "$.token");
        assertThat(token).isNotBlank().isNotEqualTo(tokenHash);
        assertThat((String) JsonPath.read(parameters, "$.newEmail")).isEqualTo(newEmail);

        var me = get("/api/v1/me", client);
        assertThat((String) JsonPath.read(me.body(), "$.email"))
                .as("до подтверждения действует прежний адрес")
                .isEqualTo(oldEmail);
        assertThat((String) JsonPath.read(me.body(), "$.pendingEmail.newEmail")).isEqualTo(newEmail);
        assertThat(notificationsOf(userId))
                .as("письмо о смене почты — не «Уведомление» в личном списке")
                .isZero();
    }

    @Test
    void secondRequestReplacesThePendingChangeAndTheFirstLinkIsUsed() throws Exception {
        UUID subject = UUID.randomUUID();
        String oldEmail = uniqueEmail("replace-old");
        String client = token(subject, oldEmail, "CLIENT");
        long userId = userId(client);
        String firstEmail = uniqueEmail("replace-first");
        String secondEmail = uniqueEmail("replace-second");

        assertThat(requestChange(client, firstEmail).statusCode()).isEqualTo(202);
        String firstToken = tokenOf(firstEmail);
        assertThat(requestChange(client, secondEmail).statusCode()).isEqualTo(202);
        String secondToken = tokenOf(secondEmail);

        assertThat(activePendingOfUser(userId)).as("активное ожидание одно").isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select new_email from accounts.pending_email_changes where user_id = ? and used_at is null",
                        String.class,
                        userId))
                .isEqualTo(secondEmail);
        assertThat(jdbc.queryForObject(
                        "select new_email from accounts.pending_email_changes where user_id = ? and used_at is not null",
                        String.class,
                        userId))
                .as("прежнее ожидание осталось строкой с отметкой использования")
                .isEqualTo(firstEmail);

        assertThat((String) JsonPath.read(get("/api/v1/me", client).body(), "$.pendingEmail.newEmail"))
                .isEqualTo(secondEmail);
        assertThat(lettersTo(firstEmail)).as("письмо ушло на первый адрес").isEqualTo(1);
        assertThat(lettersTo(secondEmail)).as("письмо ушло на второй адрес").isEqualTo(1);

        var firstLink = post("/api/v1/auth/email/confirm", null, confirmBody(firstToken));
        assertThat(firstLink.statusCode())
                .as("заменённая ссылка больше не действует")
                .isEqualTo(410);
        assertThat((String) JsonPath.read(firstLink.body(), "$.type")).isEqualTo("/errors/email-change-token-used");

        var confirmed = post("/api/v1/auth/email/confirm", null, confirmBody(secondToken));
        assertThat(confirmed.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(confirmed.body(), "$.email")).isEqualTo(secondEmail);
        assertThat(jdbc.queryForObject("select email from accounts.users where id = ?", String.class, userId))
                .isEqualTo(secondEmail);
    }

    @Test
    void takenAddressIsAConflictSeparateFromValidation() throws Exception {
        String client = token("CLIENT");
        String otherEmail = uniqueEmail("taken");
        assertThat(get("/api/v1/me", token(UUID.randomUUID(), otherEmail, "CLIENT"))
                        .statusCode())
                .isEqualTo(200);

        var localConflict = requestChange(client, otherEmail);

        assertThat(localConflict.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(localConflict.body(), "$.type")).isEqualTo("/errors/email-already-taken");

        String keycloakEmail = uniqueEmail("keycloak");
        when(identityAdmin.emailTaken(keycloakEmail)).thenReturn(true);
        var keycloakConflict = requestChange(client, keycloakEmail);

        assertThat(keycloakConflict.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(keycloakConflict.body(), "$.type")).isEqualTo("/errors/email-already-taken");

        var invalid = requestChange(client, "not-an-address");
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(invalid.body(), "$.type")).isEqualTo("/errors/validation-failed");
        assertThat((String) JsonPath.read(invalid.body(), "$.errors[0].field")).isEqualTo("newEmail");
    }

    @Test
    void currentAddressIsAValidationError() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = uniqueEmail("same");

        var response = requestChange(token(subject, email, "CLIENT"), email);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(response.body(), "$.errors[0].message"))
                .isEqualTo("Это уже ваш адрес");
    }

    @Test
    void confirmationChangesKeycloakMirrorAndSendsNoticeToOldAddress() throws Exception {
        UUID subject = UUID.randomUUID();
        String oldEmail = uniqueEmail("old");
        String newEmail = uniqueEmail("confirmed");
        String client = token(subject, oldEmail, "CLIENT");
        long userId = userId(client);
        assertThat(requestChange(client, newEmail).statusCode()).isEqualTo(202);
        String token = tokenOf(newEmail);

        var confirmed = post("/api/v1/auth/email/confirm", null, confirmBody(token));

        assertThat(confirmed.statusCode()).as("ссылка открывается без входа").isEqualTo(200);
        assertThat((String) JsonPath.read(confirmed.body(), "$.email")).isEqualTo(newEmail);
        verify(identityAdmin).changeEmail(subject, newEmail);
        assertThat(jdbc.queryForObject("select email from accounts.users where id = ?", String.class, userId))
                .isEqualTo(newEmail);
        assertThat(jdbc.queryForObject(
                        "select used_at from accounts.pending_email_changes where user_id = ?", Object.class, userId))
                .isNotNull();
        Map<String, Object> notice = noticeOf(oldEmail);
        assertThat(notice)
                .as("письмо «почта изменена» уходит на прежний адрес")
                .containsEntry("template", "EMAIL_CHANGED_NOTICE")
                .containsEntry("status", "PENDING");
        assertThat((String) notice.get("parameters")).contains(newEmail);
        assertThat(notificationsOf(userId)).isZero();

        var meWithOldToken = get("/api/v1/me", client);
        assertThat((String) JsonPath.read(meWithOldToken.body(), "$.email"))
                .as("старый токен не откатывает подтверждённый адрес")
                .isEqualTo(newEmail);
        assertThat((Object) JsonPath.read(meWithOldToken.body(), "$.pendingEmail"))
                .isNull();

        var replay = post("/api/v1/auth/email/confirm", null, confirmBody(token));
        assertThat(replay.statusCode()).isEqualTo(410);
        assertThat((String) JsonPath.read(replay.body(), "$.type")).isEqualTo("/errors/email-change-token-used");
    }

    @Test
    void unknownAndExpiredTokensAreUnderstandableErrors() throws Exception {
        var unknown = post("/api/v1/auth/email/confirm", null, confirmBody("never-issued-token"));
        assertThat(unknown.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(unknown.body(), "$.type")).isEqualTo("/errors/email-change-token-invalid");

        String client = token("CLIENT");
        String newEmail = uniqueEmail("expired");
        assertThat(requestChange(client, newEmail).statusCode()).isEqualTo(202);
        String token = tokenOf(newEmail);
        jdbc.update(
                "update accounts.pending_email_changes set expires_at = ? where new_email = ?",
                OffsetDateTime.now().minusSeconds(1),
                newEmail);

        var expired = post("/api/v1/auth/email/confirm", null, confirmBody(token));

        assertThat(expired.statusCode()).isEqualTo(410);
        assertThat((String) JsonPath.read(expired.body(), "$.type")).isEqualTo("/errors/email-change-token-expired");
        assertThat((Object) JsonPath.read(get("/api/v1/me", client).body(), "$.pendingEmail"))
                .isNull();
    }

    @Test
    void cancelRemovesPendingChangeAndIsIdempotent() throws Exception {
        String client = token("CLIENT");
        long userId = userId(client);
        assertThat(requestChange(client, uniqueEmail("cancelled")).statusCode()).isEqualTo(202);

        var first = delete("/api/v1/me/email", client);
        var second = delete("/api/v1/me/email", client);

        assertThat(first.statusCode()).isEqualTo(204);
        assertThat(second.statusCode()).isEqualTo(204);
        assertThat(activePendingOfUser(userId)).isZero();
        assertThat((Object) JsonPath.read(get("/api/v1/me", client).body(), "$.pendingEmail"))
                .isNull();
    }

    @Test
    void keycloakFailureKeepsTheOldAddressAndTheLink() throws Exception {
        UUID subject = UUID.randomUUID();
        String oldEmail = uniqueEmail("kc-fail");
        String newEmail = uniqueEmail("kc-fail-new");
        String client = token(subject, oldEmail, "CLIENT");
        long userId = userId(client);
        assertThat(requestChange(client, newEmail).statusCode()).isEqualTo(202);
        String token = tokenOf(newEmail);
        doThrow(new KeycloakUnavailableException("Keycloak не отвечает", null))
                .when(identityAdmin)
                .changeEmail(subject, newEmail);

        var failed = post("/api/v1/auth/email/confirm", null, confirmBody(token));

        assertThat(failed.statusCode()).isEqualTo(503);
        assertThat((String) JsonPath.read(failed.body(), "$.type")).isEqualTo("/errors/keycloak-unavailable");
        assertThat(jdbc.queryForObject("select email from accounts.users where id = ?", String.class, userId))
                .isEqualTo(oldEmail);
        assertThat(activePendingOfUser(userId)).as("ссылка остаётся рабочей").isEqualTo(1);

        doNothing().when(identityAdmin).changeEmail(any(), any());
        assertThat(post("/api/v1/auth/email/confirm", null, confirmBody(token)).statusCode())
                .isEqualTo(200);
    }

    @Test
    void emailChangeIsForClientsOnly() throws Exception {
        String officer = token("OFFICER");
        assertThat(requestChange(officer, uniqueEmail("officer")).statusCode()).isEqualTo(403);
        assertThat(delete("/api/v1/me/email", officer).statusCode()).isEqualTo(403);
        assertThat(requestChange(null, uniqueEmail("anonymous")).statusCode()).isEqualTo(401);
        assertThat(delete("/api/v1/me/email", null).statusCode()).isEqualTo(401);
    }

    @Test
    void dispatchSendsBothLettersAndWipesTheTokenFromTheOutbox() throws Exception {
        UUID subject = UUID.randomUUID();
        String oldEmail = uniqueEmail("dispatch");
        String newEmail = uniqueEmail("dispatch-new");
        String client = token(subject, oldEmail, "CLIENT");
        assertThat(requestChange(client, newEmail).statusCode()).isEqualTo(202);
        assertThat(post("/api/v1/auth/email/confirm", null, confirmBody(tokenOf(newEmail)))
                        .statusCode())
                .isEqualTo(200);

        assertThat(dispatchTransactionalEmails.dispatchBatch()).isGreaterThanOrEqualTo(1);

        assertThat(statusOf(newEmail)).isEqualTo("SENT");
        Map<String, Object> notice = noticeOf(oldEmail);
        assertThat(notice).containsEntry("status", "SENT");
        assertThat((String) notice.get("parameters"))
                .as("после отправки токен в базе не нужен")
                .isEqualTo("{}");
        assertThat(confirmationParameters(newEmail))
                .as("переменные шаблона стираются после отправки")
                .isEqualTo("{}");
    }

    private HttpResponse<String> requestChange(String bearer, String newEmail) throws Exception {
        return post("/api/v1/me/email", bearer, "{\"newEmail\":\"" + newEmail + "\"}");
    }

    private static String confirmBody(String token) {
        return "{\"token\":\"" + token + "\"}";
    }

    private long userId(String token) throws Exception {
        return ((Number) JsonPath.read(get("/api/v1/me", token).body(), "$.id")).longValue();
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    private String tokenOf(String newEmail) {
        return JsonPath.read(confirmationParameters(newEmail), "$.token");
    }

    private String confirmationParameters(String newEmail) {
        return jdbc.queryForObject(
                "select parameters from notifications.transactional_emails "
                        + "where recipient = ? and template = 'EMAIL_CHANGE_CONFIRMATION' order by id desc limit 1",
                String.class,
                newEmail);
    }

    private Map<String, Object> noticeOf(String oldEmail) {
        return jdbc.queryForMap(
                "select recipient, template, status, parameters from notifications.transactional_emails "
                        + "where recipient = ? and template = 'EMAIL_CHANGED_NOTICE' order by id desc limit 1",
                oldEmail);
    }

    private String statusOf(String newEmail) {
        return jdbc.queryForObject(
                "select status from notifications.transactional_emails "
                        + "where recipient = ? and template = 'EMAIL_CHANGE_CONFIRMATION' order by id desc limit 1",
                String.class,
                newEmail);
    }

    private Integer lettersTo(String email) {
        return jdbc.queryForObject(
                "select count(*) from notifications.transactional_emails where recipient = ?", Integer.class, email);
    }

    private Integer pendingFor(String newEmail) {
        return jdbc.queryForObject(
                "select count(*) from accounts.pending_email_changes where new_email = ?", Integer.class, newEmail);
    }

    private Integer activePendingOfUser(long userId) {
        return jdbc.queryForObject(
                "select count(*) from accounts.pending_email_changes where user_id = ? and used_at is null",
                Integer.class,
                userId);
    }

    private Integer notificationsOf(long userId) {
        return jdbc.queryForObject(
                "select count(*) from notifications.notifications where user_id = ?", Integer.class, userId);
    }

    private static OffsetDateTime expiresAt(Map<String, Object> pending) {
        Object value = pending.get("expires_at");
        if (value instanceof OffsetDateTime dateTime) {
            return dateTime;
        }
        return ((Timestamp) value).toInstant().atOffset(ZoneOffset.UTC);
    }
}
