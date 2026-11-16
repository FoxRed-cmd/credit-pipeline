package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

class MeApiTest extends ApiIntegrationTest {

    @Test
    void meLazilyCreatesUserAndReturnsSameId() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "client-" + subject + "@example.com";
        String token = token(subject, email, "CLIENT");

        var first = get("/api/v1/me", token);
        var second = get("/api/v1/me", token);

        assertThat(first.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(first.body(), "$.email")).isEqualTo(email);
        assertThat((String) JsonPath.read(first.body(), "$.role")).isEqualTo("CLIENT");
        long id = ((Number) JsonPath.read(first.body(), "$.id")).longValue();
        assertThat(id).isPositive();
        assertThat(((Number) JsonPath.read(second.body(), "$.id")).longValue()).isEqualTo(id);
    }

    @Test
    void parallelFirstRequestsCreateOneUserRowAndNeverFail() throws Exception {
        UUID subject = UUID.randomUUID();
        String token = token(subject, "parallel-" + subject + "@example.com", "CLIENT");

        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Callable<Integer>> calls = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                calls.add(() -> get("/api/v1/me", token).statusCode());
            }
            for (Future<Integer> result : pool.invokeAll(calls)) {
                assertThat(result.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }

        Integer rows = jdbc.queryForObject(
                "select count(*) from accounts.users where keycloak_id = ?", Integer.class, subject);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void clientCreatesAndUpdatesProfile() throws Exception {
        String token = token("CLIENT");
        String passport = nextPassportNumber();

        var created = put("/api/v1/me/profile", token, clientProfileJson(passport));
        assertThat(created.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(created.body(), "$.lastName")).isEqualTo("Блинов");
        assertThat((String) JsonPath.read(created.body(), "$.passportSeries")).isEqualTo("1234");

        var me = get("/api/v1/me", token);
        assertThat((String) JsonPath.read(me.body(), "$.clientProfile.lastName"))
                .isEqualTo("Блинов");
        assertThat((String) JsonPath.read(me.body(), "$.clientProfile.phone")).isEqualTo("+79001234567");

        String updated = """
                {
                  "lastName": "Блинов",
                  "firstName": "Кирилл",
                  "birthDate": "1998-04-12",
                  "phone": "+79007654321",
                  "passportSeries": "1234",
                  "passportNumber": "%s"
                }
                """.formatted(passport);
        var changed = put("/api/v1/me/profile", token, updated);

        assertThat(changed.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(changed.body(), "$.phone")).isEqualTo("+79007654321");
        assertThat((String) JsonPath.read(changed.body(), "$.middleName")).isNull();
        assertThat((String) JsonPath.read(get("/api/v1/me", token).body(), "$.clientProfile.middleName"))
                .isNull();
    }

    @Test
    void clientWithoutProfileGetsNoClientRowAndNoProfileInMe() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "client-" + subject + "@example.com";

        var me = get("/api/v1/me", tokenWithName(subject, email, "CLIENT", "Мария", "Петрова"));

        assertThat(me.statusCode()).isEqualTo(200);
        assertThat((Object) JsonPath.read(me.body(), "$.clientProfile")).isNull();
        long userId = ((Number) JsonPath.read(me.body(), "$.id")).longValue();
        assertThat(jdbc.queryForObject("select count(*) from clients.clients where user_id = ?", Long.class, userId))
                .isZero();
    }

    @Test
    void clientWithoutProfileGetsProfileAfterFirstSaveWithoutDuplicatingUser() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "client-" + subject + "@example.com";
        String token = tokenWithName(subject, email, "CLIENT", "Мария", "Петрова");

        var before = get("/api/v1/me", token);

        assertThat(before.statusCode()).isEqualTo(200);
        assertThat((Object) JsonPath.read(before.body(), "$.clientProfile"))
                .as("чтение /me не создаёт профиль клиента")
                .isNull();
        assertThat((String) JsonPath.read(before.body(), "$.email")).isEqualTo(email);
        long userId = ((Number) JsonPath.read(before.body(), "$.id")).longValue();
        assertThat(usersWithKeycloakId(subject)).isEqualTo(1);
        assertThat(clientRowsOf(userId)).isZero();

        var saved = put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()));

        assertThat(saved.statusCode()).isEqualTo(200);
        var after = get("/api/v1/me", token);
        assertThat((String) JsonPath.read(after.body(), "$.clientProfile.lastName"))
                .isEqualTo("Блинов");
        assertThat((String) JsonPath.read(after.body(), "$.clientProfile.firstName"))
                .isEqualTo("Кирилл");
        assertThat(((Number) JsonPath.read(after.body(), "$.id")).longValue())
                .as("сохранение профиля не создаёт вторую учётную запись")
                .isEqualTo(userId);
        assertThat(usersWithKeycloakId(subject)).isEqualTo(1);
        assertThat(usersWithEmail(email)).isEqualTo(1);
        assertThat(clientRowsOf(userId)).isEqualTo(1);
    }

    private long usersWithKeycloakId(UUID subject) {
        return jdbc.queryForObject("select count(*) from accounts.users where keycloak_id = ?", Long.class, subject);
    }

    private long usersWithEmail(String email) {
        return jdbc.queryForObject("select count(*) from accounts.users where email = ?", Long.class, email);
    }

    private long clientRowsOf(long userId) {
        return jdbc.queryForObject("select count(*) from clients.clients where user_id = ?", Long.class, userId);
    }

    @Test
    void meShowsProfileNameWhileKeycloakStillHasTheOldOne() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "client-" + subject + "@example.com";
        String token = tokenWithName(subject, email, "CLIENT", "Мария", "Петрова");
        String profile = """
                {
                  "lastName": "Иванов",
                  "firstName": "Иван",
                  "birthDate": "1998-04-12",
                  "phone": "+79001234567",
                  "passportSeries": "1234",
                  "passportNumber": "%s"
                }
                """.formatted(nextPassportNumber());

        var saved = put("/api/v1/me/profile", token, profile);
        assertThat(saved.statusCode())
                .as("недоступный Keycloak не отменяет сохранение профиля")
                .isEqualTo(200);

        var me = get("/api/v1/me", token);

        assertThat(me.statusCode())
                .as("сбой синхронизации с Keycloak не ломает /me")
                .isEqualTo(200);
        assertThat((String) JsonPath.read(me.body(), "$.clientProfile.lastName"))
                .isEqualTo("Иванов");
        assertThat((String) JsonPath.read(me.body(), "$.clientProfile.firstName"))
                .isEqualTo("Иван");
    }

    @Test
    void meSyncsChangedEmailFromToken() throws Exception {
        UUID subject = UUID.randomUUID();
        String oldEmail = "client-" + subject + "@example.com";
        String newEmail = "renamed-" + subject + "@example.com";

        assertThat(get("/api/v1/me", token(subject, oldEmail, "CLIENT")).statusCode())
                .isEqualTo(200);
        var renamed = get("/api/v1/me", token(subject, newEmail, "CLIENT"));

        assertThat((String) JsonPath.read(renamed.body(), "$.email")).isEqualTo(newEmail);
    }

    @Test
    void invalidProfileReturnsFieldErrors() throws Exception {
        String invalid = """
                {
                  "lastName": "",
                  "firstName": "Кирилл",
                  "birthDate": "2026-11-10",
                  "phone": "89001234567",
                  "passportSeries": "12",
                  "passportNumber": "abc"
                }
                """;

        var response = put("/api/v1/me/profile", token("CLIENT"), invalid);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/validation-failed");
        List<String> fields = JsonPath.read(response.body(), "$.errors[*].field");
        assertThat(fields).contains("lastName", "birthDate", "phone", "passportSeries", "passportNumber");
    }

    @Test
    void passportCannotBelongToTwoProfiles() throws Exception {
        String passport = nextPassportNumber();
        var first = put("/api/v1/me/profile", token("CLIENT"), clientProfileJson(passport));
        assertThat(first.statusCode()).isEqualTo(200);

        var second = put("/api/v1/me/profile", token("CLIENT"), clientProfileJson(passport));

        assertThat(second.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(second.body(), "$.errors[0].field")).isEqualTo("passportNumber");
    }

    @Test
    void officerCannotEditClientProfile() throws Exception {
        var response = put("/api/v1/me/profile", token("OFFICER"), clientProfileJson(nextPassportNumber()));

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/forbidden");
    }

    @Test
    void profileWithoutTokenIsUnauthorized() throws Exception {
        var response = put("/api/v1/me/profile", null, clientProfileJson(nextPassportNumber()));

        assertThat(response.statusCode()).isEqualTo(401);
    }
}
