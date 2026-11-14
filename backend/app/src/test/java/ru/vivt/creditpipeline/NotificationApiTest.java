package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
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

    @Test
    void approvalSendsDecisionAndContractLettersWithoutDuplicateStatusChange() throws Exception {
        String email = "approved-" + UUID.randomUUID() + "@example.com";
        String client = token(UUID.randomUUID(), email, "CLIENT");
        String officer = officerWithEmployeeProfile();
        assertThat(put("/api/v1/me/profile", client, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        long clientId = jdbc.queryForObject(
                "select c.id from clients.clients c join accounts.users u on u.id = c.user_id where u.email = ?",
                Long.class,
                email);

        long previousApplicationId = submitDocuments(client);
        runPipeline(previousApplicationId);
        jdbc.update(
                "update applications.credit_applications set status = 'ISSUED', decided_at = ?, updated_at = ? "
                        + "where id = ?",
                OffsetDateTime.now().minusMonths(1),
                OffsetDateTime.now().minusMonths(1),
                previousApplicationId);
        jdbc.update(
                "update clients.clients set documents_verified_at = ? where id = ?",
                OffsetDateTime.now().minusMonths(1),
                clientId);

        long applicationId = submitDocuments(client);
        pipelineActivities.checkDocumentPackage(applicationId);
        pipelineActivities.runScoring(applicationId);
        markAllRead(client, applicationId);
        pipelineActivities.applyDecision(applicationId);
        assertThat((String) JsonPath.read(
                        get("/api/v1/applications/" + applicationId, client).body(), "$.status"))
                .isEqualTo("APPROVED");

        List<Map<String, Object>> clientLetters = unreadAbout(client, applicationId);
        assertThat(clientLetters)
                .extracting(notification -> notification.get("type"))
                .containsExactlyInAnyOrder("DECISION_MADE", "CONTRACT_READY");
        assertThat((String) clientLetters.stream()
                        .filter(letter -> "DECISION_MADE".equals(letter.get("type")))
                        .findFirst()
                        .orElseThrow()
                        .get("subject"))
                .contains("одобрена");

        assertThat(notificationsAbout(officer, applicationId))
                .filteredOn(letter -> "STATUS_CHANGED".equals(letter.get("type")))
                .anyMatch(letter -> ((String) letter.get("subject")).contains("одобрена"));
    }

    @Test
    void rejectionSendsDecisionLetterInsteadOfStatusChangedToClient() throws Exception {
        String client = token("CLIENT");
        String officer = officerWithEmployeeProfile();
        assertThat(put("/api/v1/me/profile", client, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        long applicationId = submitDocuments(client, """
                { "amount": 5000000.00, "termMonths": 84, "purpose": "Покупка автомобиля" }
                """);
        pipelineActivities.checkDocumentPackage(applicationId);
        pipelineActivities.runScoring(applicationId);
        markAllRead(client, applicationId);
        pipelineActivities.applyDecision(applicationId);

        assertThat((String) JsonPath.read(
                        get("/api/v1/applications/" + applicationId, client).body(), "$.status"))
                .isEqualTo("REJECTED");

        List<Map<String, Object>> clientLetters = unreadAbout(client, applicationId);
        assertThat(clientLetters)
                .extracting(notification -> notification.get("type"))
                .containsExactly("DECISION_MADE");
        Map<String, Object> decision = clientLetters.getFirst();
        assertThat((String) decision.get("body")).contains("отказал").contains("Причина");

        assertThat(notificationsAbout(officer, applicationId))
                .filteredOn(letter -> "STATUS_CHANGED".equals(letter.get("type")))
                .isNotEmpty();
    }

    private void markAllRead(String token, long applicationId) throws Exception {
        for (Map<String, Object> notification : notificationsAbout(token, applicationId)) {
            long id = ((Number) notification.get("id")).longValue();
            assertThat(post("/api/v1/notifications/" + id + "/read", token, "").statusCode())
                    .isEqualTo(204);
        }
    }

    private List<Map<String, Object>> unreadAbout(String token, long applicationId) throws Exception {
        return notificationsAbout(token, applicationId).stream()
                .filter(notification -> notification.get("readAt") == null)
                .toList();
    }

    private List<Map<String, Object>> notificationsAbout(String token, long applicationId) throws Exception {
        var response = get("/api/v1/notifications?page=0&size=100", token);
        assertThat(response.statusCode()).isEqualTo(200);
        List<Map<String, Object>> content = JsonPath.read(response.body(), "$.content");
        return content.stream()
                .filter(notification -> notification.get("applicationId") != null
                        && ((Number) notification.get("applicationId")).longValue() == applicationId)
                .toList();
    }

    private long submitDocuments(String token) throws Exception {
        return submitDocuments(token, APPLICATION);
    }

    private long submitDocuments(String token, String applicationJson) throws Exception {
        long applicationId = createDraft(token, applicationJson);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        upload(token, applicationId, "PASSPORT", "passport.pdf");
        upload(token, applicationId, "INCOME_PROOF", "income.pdf");
        upload(token, applicationId, "EMPLOYMENT_PROOF", "employment.pdf");
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", token, "")
                        .statusCode())
                .isEqualTo(202);
        return applicationId;
    }

    private void upload(String token, long applicationId, String docType, String fileName) throws Exception {
        var response = postMultipart(
                "/api/v1/applications/" + applicationId + "/documents",
                token,
                docType,
                fileName,
                "application/pdf",
                ("%PDF-1.7\n" + docType).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThat(response.statusCode()).isEqualTo(201);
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
        return createDraft(token, APPLICATION);
    }

    private long createDraft(String token, String applicationJson) throws Exception {
        var response = post("/api/v1/applications", token, applicationJson);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }
}
