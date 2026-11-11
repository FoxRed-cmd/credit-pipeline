package ru.vivt.creditpipeline.support;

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
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Интеграционный тест на реальном PostgreSQL: Flyway, JPA и HTTP-слой проверяются
 * на той же схеме, что и стенд. Контейнер поднимается один раз на JVM.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class ApiIntegrationTest {

    protected static final String ISSUER = "http://localhost:8081/realms/credit-pipeline";

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @SuppressWarnings("resource")
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("credit_pipeline")
            .withUsername("credit_pipeline")
            .withPassword("credit_pipeline");

    private static final RSAKey SIGNING_KEY;
    private static final HttpServer JWKS_SERVER;

    static {
        POSTGRES.start();
        try {
            SIGNING_KEY = new RSAKeyGenerator(2048).keyID("test-key").generate();
            JWKS_SERVER = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            JWKS_SERVER.createContext("/certs", exchange -> {
                byte[] body = new JWKSet(SIGNING_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(body);
                }
            });
            JWKS_SERVER.start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                JWKS_SERVER.stop(0);
                POSTGRES.stop();
            }));
        } catch (IOException | JOSEException exception) {
            throw new IllegalStateException("Не удалось поднять тестовый JWKS", exception);
        }
    }

    @Value("${local.server.port}")
    protected int port;

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.security.issuer", () -> ISSUER);
        registry.add(
                "app.security.jwk-set-uri",
                () -> "http://127.0.0.1:" + JWKS_SERVER.getAddress().getPort() + "/certs");
    }

    protected HttpResponse<String> get(String path, String bearerToken) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(url(path))).GET(), bearerToken);
    }

    protected HttpResponse<String> post(String path, String bearerToken, String json) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url(path)))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        return send(request, bearerToken);
    }

    protected HttpResponse<String> put(String path, String bearerToken, String json) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url(path)))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json));
        return send(request, bearerToken);
    }

    protected HttpResponse<String> patch(String path, String bearerToken, String json) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url(path)))
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(json));
        return send(request, bearerToken);
    }

    private HttpResponse<String> send(HttpRequest.Builder request, String bearerToken) throws Exception {
        if (bearerToken != null) {
            request.header("Authorization", "Bearer " + bearerToken);
        }
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    protected String token(String role) throws Exception {
        return token(UUID.randomUUID(), role.toLowerCase() + "-" + UUID.randomUUID() + "@example.com", role);
    }

    protected String token(UUID subject, String email, String role) throws Exception {
        return token(subject, email, role, Instant.now().plusSeconds(300));
    }

    protected String token(UUID subject, String email, String role, Instant expiresAt) throws Exception {
        return token(ISSUER, subject, email, role, expiresAt);
    }

    protected String token(String issuer, UUID subject, String email, String role, Instant expiresAt) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(subject.toString())
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(expiresAt))
                .claim("email", email)
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(SIGNING_KEY.getKeyID())
                        .build(),
                claims);
        jwt.sign(new RSASSASigner(SIGNING_KEY));
        return jwt.serialize();
    }

    protected static String nextPassportNumber() {
        return "%06d".formatted(ThreadLocalRandom.current().nextInt(1, 1_000_000));
    }

    protected static String clientProfileJson(String passportNumber) {
        return """
                {
                  "lastName": "Блинов",
                  "firstName": "Кирилл",
                  "middleName": "Дмитриевич",
                  "birthDate": "1998-04-12",
                  "phone": "+79001234567",
                  "passportSeries": "1234",
                  "passportNumber": "%s"
                }
                """.formatted(passportNumber);
    }
}
