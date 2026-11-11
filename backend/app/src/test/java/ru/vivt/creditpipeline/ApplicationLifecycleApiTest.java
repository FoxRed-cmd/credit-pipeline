package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Заявка от черновика до отправки: правка, анкета, переход DRAFT → SUBMITTED и история
 * (тикет 04).
 */
class ApplicationLifecycleApiTest extends ApiIntegrationTest {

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

    private String clientWithProfile() throws Exception {
        String token = token("CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        return token;
    }

    private long createDraft(String token) throws Exception {
        var response = post("/api/v1/applications", token, NEW_APPLICATION);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }

    @Test
    void draftCanBeEditedAndShowsProfileOperationInCard() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);

        var update = patch("/api/v1/applications/" + id, token, """
                { "amount": 300000.00, "termMonths": 24, "purpose": "Ремонт кухни" }
                """);

        assertThat(update.statusCode()).isEqualTo(200);
        assertThat(((Number) JsonPath.read(update.body(), "$.amount")).doubleValue())
                .isEqualTo(300000.00);
        assertThat((Integer) JsonPath.read(update.body(), "$.termMonths")).isEqualTo(24);
        assertThat((String) JsonPath.read(update.body(), "$.purpose")).isEqualTo("Ремонт кухни");

        var card = get("/api/v1/applications/" + id, token);
        assertThat(card.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("DRAFT");
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .contains("editProfile")
                .doesNotContain("submit");
        assertThat((List<?>) JsonPath.read(card.body(), "$.history")).hasSize(1);
        assertThat((String) JsonPath.read(card.body(), "$.history[0].to")).isEqualTo("DRAFT");
        assertThat((String) JsonPath.read(card.body(), "$.history[0].event")).isEqualTo("created");
        assertThat((Object) JsonPath.read(card.body(), "$.profile")).isNull();
    }

    @Test
    void borrowerProfileIsCreatedAndReturnedInCard() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);

        var saved = put("/api/v1/applications/" + id + "/profile", token, BORROWER_PROFILE);

        assertThat(saved.statusCode()).isEqualTo(200);
        assertThat(((Number) JsonPath.read(saved.body(), "$.monthlyIncome")).doubleValue())
                .isEqualTo(85000.00);
        assertThat((String) JsonPath.read(saved.body(), "$.incomeConfirmation")).isEqualTo("CERTIFICATE");
        assertThat((String) JsonPath.read(saved.body(), "$.employmentType")).isEqualTo("PERMANENT");
        assertThat((String) JsonPath.read(saved.body(), "$.employmentStartDate"))
                .isEqualTo("2021-03-01");
        assertThat(((Number) JsonPath.read(saved.body(), "$.existingMonthlyPayments")).doubleValue())
                .isEqualTo(12000.00);

        var card = get("/api/v1/applications/" + id, token);
        assertThat(((Number) JsonPath.read(card.body(), "$.profile.monthlyIncome")).doubleValue())
                .isEqualTo(85000.00);
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .contains("editProfile", "submit");
    }

    @Test
    void unemployedBorrowerStoresNullEmploymentStartDate() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);

        var saved = put("/api/v1/applications/" + id + "/profile", token, """
                {
                  "monthlyIncome": 30000.00,
                  "incomeConfirmation": "DECLARED",
                  "employmentType": "UNEMPLOYED",
                  "existingMonthlyPayments": 0
                }
                """);

        assertThat(saved.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(saved.body(), "$.employmentType")).isEqualTo("UNEMPLOYED");
        assertThat((Object) JsonPath.read(saved.body(), "$.employmentStartDate"))
                .isNull();
    }

    @Test
    void borrowerProfileValidationReportsFieldErrors() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);

        var saved = put("/api/v1/applications/" + id + "/profile", token, """
                {
                  "monthlyIncome": 0,
                  "incomeConfirmation": "CERTIFICATE",
                  "employmentType": "PERMANENT",
                  "existingMonthlyPayments": -1
                }
                """);

        assertThat(saved.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(saved.body(), "$.type")).isEqualTo("/errors/validation-failed");
        List<String> fields = JsonPath.read(saved.body(), "$.errors[*].field");
        assertThat(fields).contains("monthlyIncome", "employmentStartDate", "existingMonthlyPayments");
    }

    @Test
    void submitWithoutBorrowerProfileIsRejected() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);

        var submit = post("/api/v1/applications/" + id + "/submit", token, "");

        assertThat(submit.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(submit.body(), "$.type")).isEqualTo("/errors/borrower-profile-required");
    }

    @Test
    void submitStartsPipelineAndApplicationRequestsDocuments() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);
        assertThat(put("/api/v1/applications/" + id + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);

        var submit = post("/api/v1/applications/" + id + "/submit", token, "");

        assertThat(submit.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(submit.body(), "$.status")).isEqualTo("NEEDS_DOCUMENTS");

        var card = get("/api/v1/applications/" + id, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("NEEDS_DOCUMENTS");
        List<Map<String, Object>> history = JsonPath.read(card.body(), "$.history");
        assertThat(history).hasSize(4);
        assertThat(history.get(1))
                .containsEntry("from", "DRAFT")
                .containsEntry("to", "SUBMITTED")
                .containsEntry("event", "submit");
        assertThat(history.get(2))
                .containsEntry("from", "SUBMITTED")
                .containsEntry("to", "DOCUMENT_CHECK")
                .containsEntry("event", "autoCheck");
        assertThat(history.get(3))
                .containsEntry("from", "DOCUMENT_CHECK")
                .containsEntry("to", "NEEDS_DOCUMENTS")
                .containsEntry("event", "requestDocuments");
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .containsExactly("uploadDocuments", "deleteDocument");
    }

    @Test
    void submittedApplicationCannotBeEditedAgain() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);
        assertThat(put("/api/v1/applications/" + id + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + id + "/submit", token, "").statusCode())
                .isEqualTo(200);

        var update = patch("/api/v1/applications/" + id, token, NEW_APPLICATION);
        assertThat(update.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(update.body(), "$.type")).isEqualTo("/errors/invalid-status-transition");

        var profile = put("/api/v1/applications/" + id + "/profile", token, BORROWER_PROFILE);
        assertThat(profile.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(profile.body(), "$.type")).isEqualTo("/errors/invalid-status-transition");

        var secondSubmit = post("/api/v1/applications/" + id + "/submit", token, "");
        assertThat(secondSubmit.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(secondSubmit.body(), "$.type"))
                .isEqualTo("/errors/invalid-status-transition");
    }

    @Test
    void clientSeesOnlyOwnApplications() throws Exception {
        String first = clientWithProfile();
        String second = clientWithProfile();
        long firstId = createDraft(first);
        long secondId = createDraft(second);

        var response = get("/api/v1/applications", first);

        assertThat(response.statusCode()).isEqualTo(200);
        List<Integer> ids = JsonPath.read(response.body(), "$.content[*].id");
        assertThat(ids).contains((int) firstId);
        assertThat(ids).doesNotContain((int) secondId);
        assertThat((String) JsonPath.read(response.body(), "$.content[0].clientName"))
                .contains("Блинов");
    }

    @Test
    void foreignClientCannotReadOrEditSomeoneElsesDraft() throws Exception {
        String owner = clientWithProfile();
        String stranger = clientWithProfile();
        long id = createDraft(owner);

        assertThat(get("/api/v1/applications/" + id, stranger).statusCode()).isEqualTo(404);
        assertThat(patch("/api/v1/applications/" + id, stranger, NEW_APPLICATION)
                        .statusCode())
                .isEqualTo(404);
        assertThat(put("/api/v1/applications/" + id + "/profile", stranger, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(404);
        assertThat(post("/api/v1/applications/" + id + "/submit", stranger, "").statusCode())
                .isEqualTo(404);
    }

    @Test
    void draftDoesNotAppearInOfficerRegistry() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);
        String officer = token("OFFICER");

        var list = get("/api/v1/applications?scope=all", officer);

        assertThat(list.statusCode()).isEqualTo(200);
        List<String> statuses = JsonPath.read(list.body(), "$.content[*].status");
        assertThat(statuses).doesNotContain("DRAFT");

        var card = get("/api/v1/applications/" + id, officer);
        assertThat(card.statusCode()).isEqualTo(404);
    }

    @Test
    void officerCannotEditOrSubmitClientDraft() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);
        String officer = token("OFFICER");

        var update = patch("/api/v1/applications/" + id, officer, NEW_APPLICATION);
        assertThat(update.statusCode()).isEqualTo(403);

        var submit = post("/api/v1/applications/" + id + "/submit", officer, "");
        assertThat(submit.statusCode()).isEqualTo(403);
    }

    @Test
    void submittedApplicationIsVisibleInOfficerRegistry() throws Exception {
        String token = clientWithProfile();
        long id = createDraft(token);
        assertThat(put("/api/v1/applications/" + id + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        assertThat(post("/api/v1/applications/" + id + "/submit", token, "").statusCode())
                .isEqualTo(200);

        var card = get("/api/v1/applications/" + id, token("OFFICER"));

        assertThat(card.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("NEEDS_DOCUMENTS");
        assertThat((String) JsonPath.read(card.body(), "$.client.passportMasked"))
                .startsWith("****");
    }
}
