package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Проверяет публичную поверхность скелета: JWT с внешним issuer и внутренним JWKS,
 * 401 без токена, Swagger UI и health.
 */
class ApiSurfaceTest extends ApiIntegrationTest {

    @Test
    void meWithoutTokenIsUnauthorized() throws Exception {
        assertThat(get("/api/v1/me", null).statusCode()).isEqualTo(401);
    }

    @Test
    void meReturnsEmailRoleAndCreatedUserId() throws Exception {
        UUID subject = UUID.randomUUID();
        String body = get("/api/v1/me", token(subject, "officer1@example.com", "OFFICER"))
                .body();

        assertThat((String) JsonPath.read(body, "$.email")).isEqualTo("officer1@example.com");
        assertThat((String) JsonPath.read(body, "$.role")).isEqualTo("OFFICER");
        assertThat(((Number) JsonPath.read(body, "$.id")).longValue()).isPositive();
    }

    @Test
    void meRejectsTokenWithForeignIssuer() throws Exception {
        String foreignIssuer = "http://evil.example/realms/credit-pipeline";
        var response = get(
                "/api/v1/me",
                token(
                        foreignIssuer,
                        UUID.randomUUID(),
                        "client1@example.com",
                        "CLIENT",
                        Instant.now().plusSeconds(300)));

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void meRejectsExpiredToken() throws Exception {
        var response = get(
                "/api/v1/me",
                token(
                        UUID.randomUUID(),
                        "client1@example.com",
                        "CLIENT",
                        Instant.now().minusSeconds(300)));

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void committedOpenApiSpecIsServedFromTheClasspath() throws Exception {
        var response = get("/openapi.yaml", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).startsWith("openapi: 3.0.0");
        assertThat(response.body()).contains("/api/v1/me");
    }

    @Test
    void swaggerUiRedirectsToItsIndexPage() throws Exception {
        var redirect = get("/swagger-ui.html", null);

        assertThat(redirect.statusCode()).isEqualTo(302);
        assertThat(redirect.headers().firstValue("Location").orElseThrow()).contains("/swagger-ui/index.html");

        assertThat(get("/swagger-ui/index.html", null).statusCode()).isEqualTo(200);
        assertThat(get("/v3/api-docs/swagger-config", null).statusCode()).isEqualTo(200);
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        var response = get("/actuator/health", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }
}
