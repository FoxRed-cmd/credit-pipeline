package ru.vivt.creditpipeline.accounts.adapter.keycloak;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.error.KeycloakUnavailableException;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;

/** Адаптер Admin API на локальной HTTP-заглушке: токен, страница, роли, блокировка и 503. */
class KeycloakIdentityAdminTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-01T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID USER_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");

    private final StubKeycloak keycloak = new StubKeycloak();
    private KeycloakIdentityAdmin adapter;

    @BeforeEach
    void setUp() throws IOException {
        keycloak.start();
        adapter = new KeycloakIdentityAdmin(
                new KeycloakAdminProperties(keycloak.baseUrl(), "credit-pipeline", "credit-pipeline-admin", "secret"),
                CLOCK);
    }

    @AfterEach
    void tearDown() {
        keycloak.stop();
    }

    @Test
    void listsUsersAndCountReusingTheServiceToken() {
        keycloak.users = """
                [
                  {"id":"%s","username":"client1","email":"client1@example.com","firstName":"Кирилл",
                   "lastName":"Блинов","enabled":true,"createdTimestamp":1767603600000,
                   "realmRoles":["CLIENT","OFFICER"]},
                  {"id":"33333333-3333-4333-8333-333333333333","username":"blocked","email":"blocked@example.com",
                   "enabled":false,"createdTimestamp":1767603600000,"realmRoles":[]}
                ]
                """.formatted(USER_ID);
        keycloak.total = 7;
        keycloak.roleMappingsByUser.put(USER_ID.toString(), """
                [{"id":"role-client","name":"CLIENT"},{"id":"role-officer","name":"OFFICER"}]
                """);
        keycloak.roleMappingsByUser.put("33333333-3333-4333-8333-333333333333", "[]");

        IdentityUserPage page = adapter.findUsers(" блинов ", 1, 20);
        adapter.findUsers("", 0, 20);

        assertThat(page.totalElements()).isEqualTo(7);
        assertThat(page.content()).hasSize(2);
        IdentityUser first = page.content().get(0);
        assertThat(first.id()).isEqualTo(USER_ID);
        assertThat(first.email()).isEqualTo("client1@example.com");
        assertThat(first.fullName()).isEqualTo("Кирилл Блинов");
        assertThat(first.role()).isEqualTo(Role.OFFICER);
        assertThat(first.enabled()).isTrue();
        assertThat(first.createdAt()).isEqualTo(OffsetDateTime.parse("2026-01-05T09:00:00Z"));
        assertThat(page.content().get(1).role())
                .as("учётка без бизнес-роли показывается клиентом, пока админ не назначит роль")
                .isEqualTo(Role.CLIENT);
        assertThat(keycloak.tokenRequests.get())
                .as("служебный токен кешируется между запросами")
                .isEqualTo(1);
        assertThat(keycloak.userQueries).hasSize(2);
        assertThat(keycloak.userQueries.get(0)).contains("first=20", "max=20", "briefRepresentation=false", "search=");
        assertThat(keycloak.userQueries.get(1)).contains("first=0", "max=20").doesNotContain("search=");
        assertThat(keycloak.countQueries).hasSize(2);
        assertThat(keycloak.countQueries.get(0)).contains("search=");
        assertThat(keycloak.countQueries.get(1)).isNull();
        assertThat(keycloak.roleMappingRequests.get())
                .as("GET /users не отдаёт роли, поэтому они читаются для каждой строки")
                .isEqualTo(4);
    }

    @Test
    void singleUserRoleIsReadFromRoleMappings() {
        keycloak.user = userJson("true");
        keycloak.roleMappingsByUser.put(USER_ID.toString(), """
                [{"id":"role-officer","name":"OFFICER"}]
                """);

        IdentityUser user = adapter.findById(USER_ID).orElseThrow();

        assertThat(user.role()).isEqualTo(Role.OFFICER);
    }

    @Test
    void missingUserIsEmptyResultAndNotAKeycloakFailure() {
        keycloak.missingUser = true;

        assertThat(adapter.findById(USER_ID)).isEmpty();
    }

    @Test
    void disablingUserSendsEnabledFlag() {
        keycloak.user = userJson("true");

        adapter.setEnabled(USER_ID, false);

        assertThat(keycloak.puts).singleElement().satisfies(put -> {
            assertThat(put.path()).isEqualTo("/admin/realms/credit-pipeline/users/" + USER_ID);
            assertThat(put.body()).contains("\"enabled\":false");
        });
    }

    @Test
    void updatingNamesSendsFirstNameAndLastName() {
        adapter.updateNames(USER_ID, "Иван", "Иванов");

        assertThat(keycloak.puts).singleElement().satisfies(put -> {
            assertThat(put.path()).isEqualTo("/admin/realms/credit-pipeline/users/" + USER_ID);
            assertThat(put.body()).contains("\"firstName\":\"Иван\"", "\"lastName\":\"Иванов\"");
        });
    }

    @Test
    void changingEmailSendsBothEmailAndUsernameBecauseLoginIsTheAddress() {
        adapter.changeEmail(USER_ID, "new@example.com");

        assertThat(keycloak.puts).singleElement().satisfies(put -> {
            assertThat(put.path()).isEqualTo("/admin/realms/credit-pipeline/users/" + USER_ID);
            assertThat(put.body()).contains("\"email\":\"new@example.com\"", "\"username\":\"new@example.com\"");
        });
    }

    @Test
    void emailTakenComparesAddressesIgnoringCaseAndSpaces() {
        keycloak.users = """
                [{"id":"%s","username":"client1@example.com","email":"Client1@Example.com"}]
                """.formatted(USER_ID);

        assertThat(adapter.emailTaken(" client1@example.com ")).isTrue();
        assertThat(keycloak.userQueries)
                .singleElement()
                .satisfies(query -> assertThat(query).contains("email=client1"));
        assertThat(adapter.emailTaken("free@example.com")).isFalse();
        assertThat(adapter.emailTaken("  ")).isFalse();
    }

    @Test
    void assigningRoleRemovesOldBusinessRolesAndAddsTheNewOne() {
        keycloak.roleMappings = """
                [{"id":"role-client","name":"CLIENT"},{"id":"role-other","name":"offline_access"}]
                """;
        keycloak.role = """
                {"id":"role-officer","name":"OFFICER"}
                """;

        adapter.assignRole(USER_ID, Role.OFFICER);

        assertThat(keycloak.deletedRoles).singleElement().satisfies(body -> {
            assertThat(body).contains("CLIENT").doesNotContain("offline_access");
        });
        assertThat(keycloak.postedRoles).singleElement().satisfies(body -> {
            assertThat(body).contains("OFFICER").doesNotContain("CLIENT");
        });
    }

    @Test
    void roleAlreadyAssignedIsNotPostedAgain() {
        keycloak.roleMappings = """
                [{"id":"role-officer","name":"OFFICER"}]
                """;

        adapter.assignRole(USER_ID, Role.OFFICER);

        assertThat(keycloak.deletedRoles).isEmpty();
        assertThat(keycloak.postedRoles).isEmpty();
    }

    @Test
    void keycloakFailureBecomesUnavailable() {
        keycloak.failUsers = true;

        assertThatThrownBy(() -> adapter.findUsers("", 0, 20))
                .isInstanceOf(KeycloakUnavailableException.class)
                .hasMessageContaining("Keycloak");
    }

    @Test
    void forbiddenResponseIsAConfigurationErrorNotAnOutage() {
        keycloak.failUsers = true;
        keycloak.failUsersStatus = 403;

        assertThatThrownBy(() -> adapter.findUsers("", 0, 20))
                .isInstanceOf(IllegalStateException.class)
                .isNotInstanceOf(KeycloakUnavailableException.class)
                .hasMessageContaining("403");
    }

    @Test
    void tokenFailureBecomesUnavailable() {
        keycloak.failToken = true;

        assertThatThrownBy(() -> adapter.findById(USER_ID)).isInstanceOf(KeycloakUnavailableException.class);
    }

    private static String userJson(String enabled) {
        return """
                {"id":"%s","username":"client1","email":"client1@example.com",
                 "enabled":%s,"createdTimestamp":1767603600000,"realmRoles":["CLIENT"]}
                """.formatted(USER_ID, enabled);
    }

    private record Recorded(String path, String body) {}

    private static final class StubKeycloak {

        private final AtomicInteger tokenRequests = new AtomicInteger();
        private final List<String> userQueries = new ArrayList<>();
        private final List<String> countQueries = new ArrayList<>();
        private final List<Recorded> puts = new ArrayList<>();
        private final List<String> deletedRoles = new ArrayList<>();
        private final List<String> postedRoles = new ArrayList<>();
        private final Map<String, String> roleMappingsByUser = new HashMap<>();
        private final AtomicInteger roleMappingRequests = new AtomicInteger();

        private HttpServer server;
        private String users = "[]";
        private String user = userJson("true");
        private String roleMappings = "[]";
        private String role = "{}";
        private int total;
        private boolean missingUser;
        private boolean failUsers;
        private int failUsersStatus = 500;
        private boolean failToken;

        void start() throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", this::handle);
            server.start();
        }

        void stop() {
            server.stop(0);
        }

        String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        private void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getRawQuery();
            String method = exchange.getRequestMethod();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

            if (path.endsWith("/protocol/openid-connect/token")) {
                if (failToken) {
                    respond(exchange, 500, "{}");
                    return;
                }
                tokenRequests.incrementAndGet();
                respond(exchange, 200, "{\"access_token\":\"service-token\",\"expires_in\":300}");
                return;
            }
            if (method.equals("GET") && path.endsWith("/users")) {
                userQueries.add(query);
                if (failUsers) {
                    respond(exchange, failUsersStatus, "{}");
                    return;
                }
                respond(exchange, 200, users);
                return;
            }
            if (method.equals("GET") && path.endsWith("/users/count")) {
                countQueries.add(query);
                respond(exchange, 200, Integer.toString(total));
                return;
            }
            if (method.equals("GET") && path.matches(".*/users/[^/]+$")) {
                if (missingUser) {
                    respond(exchange, 404, "{}");
                    return;
                }
                respond(exchange, 200, user);
                return;
            }
            if (method.equals("PUT") && path.matches(".*/users/[^/]+$")) {
                puts.add(new Recorded(path, body));
                respond(exchange, 204, "");
                return;
            }
            if (method.equals("GET") && path.endsWith("/role-mappings/realm")) {
                roleMappingRequests.incrementAndGet();
                String userId = path.substring(path.lastIndexOf("/users/") + 7, path.indexOf("/role-mappings"));
                respond(exchange, 200, roleMappingsByUser.getOrDefault(userId, roleMappings));
                return;
            }
            if (method.equals("DELETE") && path.endsWith("/role-mappings/realm")) {
                deletedRoles.add(body);
                respond(exchange, 204, "");
                return;
            }
            if (method.equals("POST") && path.endsWith("/role-mappings/realm")) {
                postedRoles.add(body);
                respond(exchange, 204, "");
                return;
            }
            if (method.equals("GET") && path.contains("/roles/")) {
                respond(exchange, 200, role);
                return;
            }
            respond(exchange, 404, "{}");
        }

        private static void respond(HttpExchange exchange, int status, String body) throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(bytes);
                }
            }
            exchange.close();
        }
    }
}
