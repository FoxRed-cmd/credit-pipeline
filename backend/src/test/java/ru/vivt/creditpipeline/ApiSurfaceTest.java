package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Проверяет публичную поверхность скелета: JWT с внешним issuer и внутренним JWKS,
 * 401 без токена, Swagger UI и health.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiSurfaceTest {

    private static final String ISSUER = "http://localhost:8081/realms/credit-pipeline";
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private static RSAKey signingKey;
    private static HttpServer jwksServer;

    @Value("${local.server.port}")
    private int port;

    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) throws IOException, JOSEException {
        signingKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
        jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        jwksServer.createContext("/certs", exchange -> {
            byte[] body = new JWKSet(signingKey.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        jwksServer.start();

        registry.add("app.security.issuer", () -> ISSUER);
        registry.add(
                "app.security.jwk-set-uri",
                () -> "http://127.0.0.1:" + jwksServer.getAddress().getPort() + "/certs");
    }

    @AfterAll
    static void stopJwksServer() {
        if (jwksServer != null) {
            jwksServer.stop(0);
        }
    }

    @Test
    void meWithoutTokenIsUnauthorized() throws Exception {
        assertThat(get("/api/v1/me", null).statusCode()).isEqualTo(401);
    }

    @Test
    void meReturnsEmailAndRoleFromToken() throws Exception {
        String body = get("/api/v1/me", token(ISSUER, "OFFICER", Instant.now().plusSeconds(300)))
                .body();

        assertThat((String) JsonPath.read(body, "$.email")).isEqualTo("officer1@example.com");
        assertThat((String) JsonPath.read(body, "$.role")).isEqualTo("OFFICER");
        assertThat(body).contains("\"id\":null");
    }

    @Test
    void meRejectsTokenWithForeignIssuer() throws Exception {
        String foreignIssuer = "http://evil.example/realms/credit-pipeline";
        HttpResponse<String> response =
                get("/api/v1/me", token(foreignIssuer, "CLIENT", Instant.now().plusSeconds(300)));

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void meRejectsExpiredToken() throws Exception {
        HttpResponse<String> response =
                get("/api/v1/me", token(ISSUER, "CLIENT", Instant.now().minusSeconds(300)));

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void committedOpenApiSpecIsServedFromTheClasspath() throws Exception {
        HttpResponse<String> response = get("/openapi.yaml", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).startsWith("openapi: 3.0.0");
        assertThat(response.body()).contains("/api/v1/me");
    }

    @Test
    void swaggerUiRedirectsToItsIndexPage() throws Exception {
        HttpResponse<String> redirect = get("/swagger-ui.html", null);

        assertThat(redirect.statusCode()).isEqualTo(302);
        assertThat(redirect.headers().firstValue("Location").orElseThrow()).contains("/swagger-ui/index.html");

        assertThat(get("/swagger-ui/index.html", null).statusCode()).isEqualTo(200);
        assertThat(get("/v3/api-docs/swagger-config", null).statusCode()).isEqualTo(200);
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        HttpResponse<String> response = get("/actuator/health", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    private HttpResponse<String> get(String path, String bearerToken) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET();
        if (bearerToken != null) {
            request.header("Authorization", "Bearer " + bearerToken);
        }
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String token(String issuer, String role, Instant expiresAt) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("a3333333-3333-4333-8333-333333333331")
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(expiresAt))
                .claim("email", role.equals("OFFICER") ? "officer1@example.com" : "client1@example.com")
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(signingKey.getKeyID())
                        .build(),
                claims);
        jwt.sign(new RSASSASigner(signingKey));
        return jwt.serialize();
    }
}
