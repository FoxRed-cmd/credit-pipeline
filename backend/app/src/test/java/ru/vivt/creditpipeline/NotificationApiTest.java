package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Уведомления при смене статуса (тикет 08): клиент и специалист получают строку
 * {@code STATUS_CHANGED}, отметка прочтения идемпотентна, чужая строка скрыта за 404.
 */
class NotificationApiTest extends ApiIntegrationTest {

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
    void statusChangeNotifiesClientAndSpecialistsAndMarkReadIsIdempotent() throws Exception {
        String officer = officerWithEmployeeProfile();
        String client = clientWithProfile();
        long applicationId = createDraft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);

        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client, "")
                        .statusCode())
                .isEqualTo(202);

        var clientList = get("/api/v1/notifications", client);
        assertThat(clientList.statusCode()).isEqualTo(200);
        List<String> clientTypes = JsonPath.read(clientList.body(), "$.content[*].type");
        assertThat(clientTypes).contains("STATUS_CHANGED");
        assertThat((String) JsonPath.read(clientList.body(), "$.content[0].subject"))
                .contains("Статус заявки");

        var officerList = get("/api/v1/notifications", officer);
        assertThat(officerList.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<List<String>>read(officerList.body(), "$.content[*].type"))
                .contains("STATUS_CHANGED");
        assertThat((String) JsonPath.read(officerList.body(), "$.content[0].subject"))
                .contains("Заявка")
                .contains("отправлена");

        int notificationId = ((Number) JsonPath.read(clientList.body(), "$.content[0].id")).intValue();
        assertThat(post("/api/v1/notifications/" + notificationId + "/read", client, "")
                        .statusCode())
                .isEqualTo(204);
        assertThat(post("/api/v1/notifications/" + notificationId + "/read", client, "")
                        .statusCode())
                .isEqualTo(204);

        var afterRead = get("/api/v1/notifications", client);
        assertThat((Object) JsonPath.read(afterRead.body(), "$.content[0].readAt"))
                .isNotNull();

        String stranger = clientWithProfile();
        assertThat(post("/api/v1/notifications/" + notificationId + "/read", stranger, "")
                        .statusCode())
                .isEqualTo(404);
        assertThat((String) JsonPath.read(
                        post("/api/v1/notifications/" + notificationId + "/read", stranger, "")
                                .body(),
                        "$.type"))
                .isEqualTo("/errors/not-found");
    }

    @Test
    void cancellationIsPublishedAsStatusChangedForBothSides() throws Exception {
        String officer = officerWithEmployeeProfile();
        String client = clientWithProfile();
        long applicationId = createDraft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client, "")
                        .statusCode())
                .isEqualTo(202);
        approveApplication(applicationId);

        assertThat(post("/api/v1/applications/" + applicationId + "/decline", client, "{\"reason\":\"Дорого\"}")
                        .statusCode())
                .isEqualTo(200);

        var clientList = get("/api/v1/notifications", client);
        assertThat((String) JsonPath.read(clientList.body(), "$.content[0].type"))
                .isEqualTo("STATUS_CHANGED");
        assertThat((String) JsonPath.read(clientList.body(), "$.content[0].subject"))
                .contains("Отказ")
                .contains("принят");
        assertThat((String) JsonPath.read(clientList.body(), "$.content[0].body"))
                .contains("закрыта");

        var officerList = get("/api/v1/notifications", officer);
        assertThat((String) JsonPath.read(officerList.body(), "$.content[0].type"))
                .isEqualTo("STATUS_CHANGED");
        assertThat((String) JsonPath.read(officerList.body(), "$.content[0].body"))
                .contains("Клиент отказался")
                .contains("закрыта");
    }

    @Test
    void expiryIsPublishedAsStatusChanged() throws Exception {
        String client = clientWithProfile();
        long applicationId = createDraft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client, "")
                        .statusCode())
                .isEqualTo(202);
        approveApplication(applicationId);
        jdbc.update(
                "update applications.credit_applications set approval_expires_at = now() - interval '1 hour' "
                        + "where id = ?",
                applicationId);

        var signed = post("/api/v1/applications/" + applicationId + "/sign", client, "");

        assertThat(signed.statusCode()).isEqualTo(409);
        var notifications = get("/api/v1/notifications", client);
        assertThat((String) JsonPath.read(notifications.body(), "$.content[0].type"))
                .isEqualTo("STATUS_CHANGED");
        assertThat((String) JsonPath.read(notifications.body(), "$.content[0].subject"))
                .contains("Срок одобрения");
    }

    private String officerWithEmployeeProfile() throws Exception {
        String token = token(UUID.randomUUID(), "officer-" + UUID.randomUUID() + "@example.com", "OFFICER");
        var me = get("/api/v1/me", token);
        long userId = ((Number) JsonPath.read(me.body(), "$.id")).longValue();
        jdbc.update(
                "insert into accounts.employees (user_id, last_name, first_name, middle_name, position) "
                        + "values (?, 'Петрова', 'Анна', 'Игоревна', 'Кредитный специалист')",
                userId);
        return token;
    }

    private String clientWithProfile() throws Exception {
        String token = token("CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        return token;
    }

    private long createDraft(String token) throws Exception {
        var response = post("/api/v1/applications", token, APPLICATION);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }
}
