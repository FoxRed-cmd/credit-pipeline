package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

class ApplicationApiTest extends ApiIntegrationTest {

    private static final String NEW_APPLICATION = """
            { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
            """;

    private void createProfile(String token) throws Exception {
        var response = put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()));
        assertThat(response.statusCode()).isEqualTo(200);
    }

    @Test
    void clientWithoutProfileCannotCreateApplication() throws Exception {
        var response = post("/api/v1/applications", token("CLIENT"), NEW_APPLICATION);

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/profile-required");
        assertThat((String) JsonPath.read(response.body(), "$.profileUrl")).isEqualTo("/profile");
    }

    @Test
    void clientWithProfileCreatesDraftWithNumber() throws Exception {
        String token = token("CLIENT");
        createProfile(token);

        var response = post("/api/v1/applications", token, NEW_APPLICATION);

        assertThat(response.statusCode()).isEqualTo(201);
        String number = JsonPath.read(response.body(), "$.number");
        assertThat(number).matches("КЗ-\\d{4}-\\d{6}");
        assertThat((String) JsonPath.read(response.body(), "$.status")).isEqualTo("DRAFT");
        assertThat(((Number) JsonPath.read(response.body(), "$.amount")).doubleValue())
                .isEqualTo(450000.00);
        assertThat(((Number) JsonPath.read(response.body(), "$.id")).longValue())
                .isPositive();
    }

    @Test
    void invalidApplicationReturnsFieldErrors() throws Exception {
        String token = token("CLIENT");
        createProfile(token);

        var response = post("/api/v1/applications", token, """
                { "amount": 0, "termMonths": 3, "purpose": "дом" }
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/validation-failed");
        List<String> fields = JsonPath.read(response.body(), "$.errors[*].field");
        assertThat(fields).contains("amount", "termMonths", "purpose");
    }

    @Test
    void officerCannotCreateApplication() throws Exception {
        var response = post("/api/v1/applications", token("OFFICER"), NEW_APPLICATION);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/forbidden");
    }
}
