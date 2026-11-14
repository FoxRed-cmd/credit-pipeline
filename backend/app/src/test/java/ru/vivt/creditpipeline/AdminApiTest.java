package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jayway.jsonpath.JsonPath;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.vivt.creditpipeline.accounts.api.error.KeycloakUnavailableException;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Админка (тикет 12): справочник из Keycloak, PATCH через Admin API, 503 без падения
 * страницы, журнал с фильтрами и аудит входа/создания/смены статуса/админских действий.
 */
class AdminApiTest extends ApiIntegrationTest {

    private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-02-01T08:00:00Z");
    private static final String NEW_APPLICATION = """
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

    @MockitoBean
    private IdentityAdmin identityAdmin;

    @Test
    void usersPageIsAvailableOnlyToAdmin() throws Exception {
        assertThat(get("/api/v1/admin/users", null).statusCode()).isEqualTo(401);
        assertThat(get("/api/v1/admin/users", token("CLIENT")).statusCode()).isEqualTo(403);
        assertThat(get("/api/v1/admin/users", token("OFFICER")).statusCode()).isEqualTo(403);
    }

    @Test
    void usersPageComesFromKeycloakWithSearchAndPagination() throws Exception {
        IdentityUser user = identityUser("Клиент", "Клиентов", "client1@example.com", Role.CLIENT, true);
        when(identityAdmin.findUsers(eq("клиент"), eq(1), eq(5))).thenReturn(new IdentityUserPage(List.of(user), 6));

        var response = get("/api/v1/admin/users?page=1&size=5&search=клиент", token("ADMIN"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(response.body(), "$.content")).hasSize(1);
        assertThat(((Number) JsonPath.read(response.body(), "$.page")).intValue())
                .isEqualTo(1);
        assertThat(((Number) JsonPath.read(response.body(), "$.size")).intValue())
                .isEqualTo(5);
        assertThat(((Number) JsonPath.read(response.body(), "$.totalElements")).intValue())
                .isEqualTo(6);
        assertThat(((Number) JsonPath.read(response.body(), "$.totalPages")).intValue())
                .isEqualTo(2);
        assertThat((String) JsonPath.read(response.body(), "$.content[0].email"))
                .isEqualTo("client1@example.com");
        assertThat((String) JsonPath.read(response.body(), "$.content[0].role")).isEqualTo("CLIENT");
        assertThat((Boolean) JsonPath.read(response.body(), "$.content[0].enabled"))
                .isTrue();
        assertThat((String) JsonPath.read(response.body(), "$.content[0].fullName"))
                .isEqualTo("Клиент Клиентов");
        assertThat(((Number) JsonPath.read(response.body(), "$.content[0].id")).longValue())
                .isPositive();
        assertThat(jdbc.queryForObject(
                        "select count(*) from accounts.users where keycloak_id = ?", Integer.class, user.id()))
                .as("локальный профиль создаётся лениво по странице Keycloak")
                .isEqualTo(1);
    }

    @Test
    void pageSizeAboveMaximumIsClamped() throws Exception {
        when(identityAdmin.findUsers(anyString(), anyInt(), anyInt())).thenReturn(new IdentityUserPage(List.of(), 0));

        var response = get("/api/v1/admin/users?size=1000", token("ADMIN"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(((Number) JsonPath.read(response.body(), "$.size")).intValue())
                .isEqualTo(100);
        verify(identityAdmin).findUsers("", 0, 100);
    }

    @Test
    void disablingAccountCallsKeycloakAndWritesAudit() throws Exception {
        IdentityUser user = identityUser("Клиент", "Клиентов", uniqueEmail("blocked"), Role.CLIENT, true);
        when(identityAdmin.findUsers(anyString(), anyInt(), anyInt()))
                .thenReturn(new IdentityUserPage(List.of(user), 1));
        when(identityAdmin.findById(user.id())).thenReturn(Optional.of(user));
        String adminToken = token("ADMIN");

        long localId = listFirstId(adminToken);

        var response = patch("/api/v1/admin/users/" + localId, adminToken, """
                { "enabled": false }
                """);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(response.body(), "$.enabled")).isFalse();
        verify(identityAdmin).setEnabled(user.id(), false);
        verify(identityAdmin, never()).assignRole(any(), any());
        Map<String, Object> audit = jdbc.queryForMap(
                "select actor_id, action, entity_type, entity_id, details::text as details "
                        + "from audit.audit_log where entity_type = 'User' and action = 'UPDATE' and entity_id = ?",
                localId);
        assertThat(audit.get("actor_id")).isNotNull();
        assertThat(audit.get("details").toString()).contains("\"enabled\": false");
    }

    @Test
    void changingRoleCallsKeycloakAndReturnsNewRole() throws Exception {
        IdentityUser user = identityUser("Клиент", "Клиентов", uniqueEmail("promote"), Role.CLIENT, true);
        when(identityAdmin.findUsers(anyString(), anyInt(), anyInt()))
                .thenReturn(new IdentityUserPage(List.of(user), 1));
        when(identityAdmin.findById(user.id())).thenReturn(Optional.of(user));
        String adminToken = token("ADMIN");

        long localId = listFirstId(adminToken);

        var response = patch("/api/v1/admin/users/" + localId, adminToken, """
                { "role": "OFFICER" }
                """);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(response.body(), "$.role")).isEqualTo("OFFICER");
        verify(identityAdmin).assignRole(user.id(), Role.OFFICER);
    }

    @Test
    void emptyPatchAndUnknownAccountReturnClientErrors() throws Exception {
        IdentityUser user = identityUser("Клиент", "Клиентов", uniqueEmail("empty"), Role.CLIENT, true);
        when(identityAdmin.findUsers(anyString(), anyInt(), anyInt()))
                .thenReturn(new IdentityUserPage(List.of(user), 1));
        String adminToken = token("ADMIN");
        long localId = listFirstId(adminToken);

        var empty = patch("/api/v1/admin/users/" + localId, adminToken, "{}");
        var missing = patch("/api/v1/admin/users/999999", adminToken, """
                { "enabled": false }
                """);

        assertThat(empty.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(empty.body(), "$.type")).isEqualTo("/errors/validation-failed");
        assertThat(missing.statusCode()).isEqualTo(404);
        assertThat((String) JsonPath.read(missing.body(), "$.type")).isEqualTo("/errors/not-found");
    }

    @Test
    void keycloakOutageGives503InsteadOfPageFailure() throws Exception {
        when(identityAdmin.findUsers(anyString(), anyInt(), anyInt()))
                .thenThrow(new KeycloakUnavailableException("down", new IllegalStateException()));

        var response = get("/api/v1/admin/users", token("ADMIN"));

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/keycloak-unavailable");
    }

    @Test
    void patchDuringKeycloakOutageGives503() throws Exception {
        IdentityUser user = identityUser("Клиент", "Клиентов", uniqueEmail("outage"), Role.CLIENT, true);
        when(identityAdmin.findUsers(anyString(), anyInt(), anyInt()))
                .thenReturn(new IdentityUserPage(List.of(user), 1));
        when(identityAdmin.findById(user.id()))
                .thenThrow(new KeycloakUnavailableException("down", new IllegalStateException()));
        String adminToken = token("ADMIN");
        long localId = listFirstId(adminToken);

        var response = patch("/api/v1/admin/users/" + localId, adminToken, """
                { "enabled": false }
                """);

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/keycloak-unavailable");
    }

    @Test
    void auditPageIsAvailableOnlyToAdmin() throws Exception {
        assertThat(get("/api/v1/admin/audit", token("OFFICER")).statusCode()).isEqualTo(403);
    }

    @Test
    void auditLogFiltersByPeriodUserAndAction() throws Exception {
        String adminToken = token("ADMIN");
        long actorId = meId(token("CLIENT"));
        String actorEmail = jdbc.queryForObject("select email from accounts.users where id = ?", String.class, actorId);
        insertAudit(actorId, "LOGIN", "User", actorId, OffsetDateTime.of(2026, 2, 2, 10, 0, 0, 0, ZoneOffset.UTC));
        insertAudit(
                actorId,
                "DECISION",
                "CreditApplication",
                42L,
                OffsetDateTime.of(2026, 2, 3, 10, 0, 0, 0, ZoneOffset.UTC));
        insertAudit(
                actorId,
                "DECISION",
                "CreditApplication",
                43L,
                OffsetDateTime.of(2026, 2, 10, 10, 0, 0, 0, ZoneOffset.UTC));

        var byUser = get("/api/v1/admin/audit?size=100&actorEmail=" + actorEmail, adminToken);
        var byAction = get("/api/v1/admin/audit?size=100&actorEmail=" + actorEmail + "&action=DECISION", adminToken);
        var byPeriod = get(
                "/api/v1/admin/audit?size=100&actorEmail=" + actorEmail
                        + "&createdFrom=2026-02-03&createdTo=2026-02-03",
                adminToken);

        assertThat(byUser.statusCode()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(byUser.body(), "$.content"))
                .as("три вставленные записи и LOGIN от GET /me")
                .hasSize(4);
        assertThat((List<String>) JsonPath.read(byUser.body(), "$.content[*].action"))
                .contains("LOGIN", "DECISION");
        assertThat((List<String>) JsonPath.read(byUser.body(), "$.content[*].actorEmail"))
                .containsOnly(actorEmail);
        assertThat((List<String>) JsonPath.read(byAction.body(), "$.content[*].action"))
                .containsOnly("DECISION");
        assertThat((List<?>) JsonPath.read(byAction.body(), "$.content")).hasSize(2);
        assertThat((List<?>) JsonPath.read(byPeriod.body(), "$.content")).hasSize(1);
        assertThat(((Number) JsonPath.read(byPeriod.body(), "$.content[0].entityId")).longValue())
                .isEqualTo(42L);
    }

    @Test
    void unknownAuditActionIsValidationError() throws Exception {
        var response = get("/api/v1/admin/audit?action=SIGNED", token("ADMIN"));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((List<String>) JsonPath.read(response.body(), "$.errors[*].field"))
                .contains("action");
    }

    @Test
    void loginApplicationCreationAndStatusChangeAreAudited() throws Exception {
        String clientToken = token("CLIENT");
        long clientId = meId(clientToken);
        meId(clientToken);
        assertThat(countAudit(clientId, "LOGIN", "User"))
                .as("повторный /me в той же сессии не дублирует вход")
                .isEqualTo(1);

        assertThat(put("/api/v1/me/profile", clientToken, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        var created = post("/api/v1/applications", clientToken, NEW_APPLICATION);
        assertThat(created.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(countAudit(clientId, "CREATE", "CreditApplication")).isEqualTo(1);

        assertThat(put("/api/v1/applications/" + applicationId + "/profile", clientToken, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", clientToken, "")
                        .statusCode())
                .isEqualTo(202);

        Map<String, Object> statusChange = jdbc.queryForMap(
                "select actor_id, details::text as details from audit.audit_log "
                        + "where action = 'STATUS_CHANGE' and entity_type = 'CreditApplication' and entity_id = ?",
                applicationId);
        assertThat(statusChange.get("actor_id")).isEqualTo(clientId);
        assertThat(statusChange.get("details").toString())
                .contains("\"from\": \"DRAFT\"")
                .contains("\"to\": \"SUBMITTED\"");
    }

    @Test
    void automaticDocumentCheckIsAuditedAsSystemActor() throws Exception {
        String clientToken = token("CLIENT");
        assertThat(put("/api/v1/me/profile", clientToken, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        long applicationId = ((Number) JsonPath.read(
                        post("/api/v1/applications", clientToken, NEW_APPLICATION)
                                .body(),
                        "$.id"))
                .longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", clientToken, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", clientToken, "")
                        .statusCode())
                .isEqualTo(202);
        runPipeline(applicationId);

        List<Map<String, Object>> changes = jdbc.queryForList(
                "select actor_id, details::text as details from audit.audit_log "
                        + "where action = 'STATUS_CHANGE' and entity_type = 'CreditApplication' and entity_id = ? "
                        + "order by id",
                applicationId);

        assertThat(changes).anySatisfy(change -> {
            assertThat(change.get("actor_id")).isNull();
            assertThat(change.get("details").toString()).contains("\"actor\": \"система\"");
        });
    }

    private long listFirstId(String adminToken) throws Exception {
        var response = get("/api/v1/admin/users", adminToken);
        assertThat(response.statusCode()).isEqualTo(200);
        return ((Number) JsonPath.read(response.body(), "$.content[0].id")).longValue();
    }

    private long meId(String token) throws Exception {
        return ((Number) JsonPath.read(get("/api/v1/me", token).body(), "$.id")).longValue();
    }

    private int countAudit(long actorId, String action, String entityType) {
        return jdbc.queryForObject(
                "select count(*) from audit.audit_log where actor_id = ? and action = ? and entity_type = ?",
                Integer.class,
                actorId,
                action,
                entityType);
    }

    private void insertAudit(long actorId, String action, String entityType, long entityId, OffsetDateTime createdAt) {
        jdbc.update(
                "insert into audit.audit_log (actor_id, action, entity_type, entity_id, details, created_at) "
                        + "values (?, ?, ?, ?, '{}'::jsonb, ?)",
                actorId,
                action,
                entityType,
                entityId,
                createdAt);
    }

    private static IdentityUser identityUser(
            String firstName, String lastName, String email, Role role, boolean enabled) {
        return new IdentityUser(UUID.randomUUID(), email, email, firstName, lastName, enabled, role, CREATED_AT);
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }
}
