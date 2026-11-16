package ru.vivt.creditpipeline.support;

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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import ru.vivt.creditpipeline.decision.domain.service.AnnuitySchedule;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;

/**
 * Интеграционный тест на реальных PostgreSQL и MinIO: Flyway, JPA, S3 и HTTP-слой
 * проверяются на тех же контейнерах-образах, что и стенд. Контейнеры поднимаются один раз
 * на JVM.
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

    @SuppressWarnings("resource")
    private static final GenericContainer<?> MINIO = new GenericContainer<>(
                    DockerImageName.parse("bitnamilegacy/minio:2025.5.24"))
            .withEnv("MINIO_ROOT_USER", "minioadmin")
            .withEnv("MINIO_ROOT_PASSWORD", "minioadmin")
            .withExposedPorts(9000)
            .waitingFor(Wait.forHttp("/minio/health/live").forPort(9000).withStartupTimeout(Duration.ofMinutes(2)));

    private static final RSAKey SIGNING_KEY;
    private static final HttpServer JWKS_SERVER;

    static {
        POSTGRES.start();
        MINIO.start();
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
                MINIO.stop();
                POSTGRES.stop();
            }));
        } catch (IOException | JOSEException exception) {
            throw new IllegalStateException("Не удалось поднять тестовый JWKS", exception);
        }
    }

    @Value("${local.server.port}")
    protected int port;

    @Autowired
    protected PipelineActivities pipelineActivities;

    @Autowired
    protected JdbcTemplate jdbc;

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.security.issuer", () -> ISSUER);
        registry.add(
                "app.security.jwk-set-uri",
                () -> "http://127.0.0.1:" + JWKS_SERVER.getAddress().getPort() + "/certs");
        registry.add("app.documents.endpoint", ApiIntegrationTest::minioUrl);
        registry.add("app.documents.public-endpoint", ApiIntegrationTest::minioUrl);
        registry.add("app.documents.access-key", () -> "minioadmin");
        registry.add("app.documents.secret-key", () -> "minioadmin");
        registry.add("app.documents.bucket", () -> "documents");
        registry.add("app.sms.mock", () -> true);
        registry.add("app.identity-verification.secret", () -> "test-identity-secret");
        registry.add("app.email-change.secret", () -> "test-email-change-secret");
        // Интеграционные тесты не поднимают Temporal: воркеры и релей outbox выключены,
        // клиент создаётся лениво и не стучится в localhost:7233.
        registry.add("spring.temporal.start-workers", () -> false);
        registry.add("app.pipeline.relay.enabled", () -> false);
        // Шедуллер почты в тестах запускается вручную: без SMTP он не должен шуметь в фоне.
        registry.add("app.notifications.relay.enabled", () -> false);
        registry.add("app.frontend-base-url", () -> "http://frontend.test");
    }

    private static String minioUrl() {
        return "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000);
    }

    protected HttpResponse<String> get(String path, String bearerToken) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(url(path))).GET(), bearerToken);
    }

    /**
     * Прогоняет шаги конвейера вручную: в интеграционных тестах Temporal выключен, поэтому
     * активности не вызываются. Это тот же публичный контракт, что и у воркфлоу.
     */
    protected void runPipeline(long applicationId) {
        if (pipelineActivities.checkDocumentPackage(applicationId) == DocumentCheckResult.NEEDS_DOCUMENTS) {
            return;
        }
        pipelineActivities.runScoring(applicationId);
        pipelineActivities.applyDecision(applicationId);
    }

    /**
     * Принудительно одобряет заявку и создаёт договор напрямую в схеме decision. Так тесты,
     * которым важен только статус {@code APPROVED} (подтверждение личности), не проходят
     * весь скоринговый путь; продакшн-путь проверяет {@code ContractSigningApiTest}.
     */
    protected void approveApplication(long applicationId) {
        OffsetDateTime now = OffsetDateTime.now();
        Map<String, Object> terms = jdbc.queryForMap(
                "select amount, term_months from applications.credit_applications where id = ?", applicationId);
        BigDecimal amount = (BigDecimal) terms.get("amount");
        int termMonths = ((Number) terms.get("term_months")).intValue();
        BigDecimal rate = new BigDecimal("18.50");
        BigDecimal payment = AnnuitySchedule.monthlyPayment(amount, termMonths, rate);
        jdbc.update(
                "update applications.credit_applications set status = 'APPROVED', current_score = 700, "
                        + "current_pdn = 25.00, current_rate = ?, monthly_payment = ?, decided_at = ?, "
                        + "approval_expires_at = ?, updated_at = ? where id = ?",
                rate,
                payment,
                now,
                now.plusDays(14),
                now,
                applicationId);
        Long decisionId = jdbc.queryForObject(
                "insert into decision.credit_decisions (application_id, decision, reason, approved_amount, "
                        + "approved_term_months, interest_rate, mode, decided_by, created_at) "
                        + "values (?, 'APPROVED', 'тестовая заявка', ?, ?, ?, 'AUTO', null, ?) returning id",
                Long.class,
                applicationId,
                amount,
                termMonths,
                rate,
                now);
        // Номер из той же последовательности, что и у продакшн-генератора: номер по id
        // заявки мог совпасть с уже выданным и ронять следующий реальный договор.
        Long contractNumber = jdbc.queryForObject("select nextval('decision.credit_contract_number_seq')", Long.class);
        jdbc.update(
                "insert into decision.credit_contracts (application_id, decision_id, contract_number, amount, "
                        + "monthly_payment, term_months, interest_rate, first_payment_date, created_at) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                applicationId,
                decisionId,
                "ДК-%d-%06d".formatted(now.getYear(), contractNumber),
                amount,
                payment,
                termMonths,
                rate,
                now.toLocalDate().plusMonths(1),
                now);
    }

    /**
     * Отправляет заявку после загрузки полного пакета. Нужен большинству сценариев, которые
     * проверяют шаги после отправки, а не саму проверку комплектности. Повторная отправка
     * в недефолтном статусе ничего не загружает и возвращает ответ как есть.
     */
    protected HttpResponse<String> submitWithDocuments(String bearerToken, long applicationId) throws Exception {
        uploadRequiredDocuments(bearerToken, applicationId);
        return post("/api/v1/applications/" + applicationId + "/submit", bearerToken, "");
    }

    /** Загружает недостающие обязательные документы, если заявка ещё в {@code DRAFT}. */
    protected void uploadRequiredDocuments(String bearerToken, long applicationId) throws Exception {
        var card = get("/api/v1/applications/" + applicationId, bearerToken);
        if (card.statusCode() != 200 || !"DRAFT".equals((String) JsonPath.read(card.body(), "$.status"))) {
            return;
        }
        List<String> present = JsonPath.read(card.body(), "$.documents[*].docType");
        for (String type : List.of("PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF")) {
            if (!present.contains(type)) {
                postMultipart(
                        "/api/v1/applications/" + applicationId + "/documents",
                        bearerToken,
                        type,
                        type.toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 8) + ".pdf",
                        "application/pdf",
                        ("%PDF-1.7\n" + type).getBytes(StandardCharsets.UTF_8));
            }
        }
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

    protected HttpResponse<String> delete(String path, String bearerToken) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(url(path))).DELETE(), bearerToken);
    }

    protected HttpResponse<String> postMultipart(
            String path, String bearerToken, String docType, String fileName, String contentType, byte[] content)
            throws Exception {
        String boundary = "----creditpipeline" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeAscii(body, "--" + boundary + "\r\n");
        writeAscii(body, "Content-Disposition: form-data; name=\"docType\"\r\n\r\n" + docType + "\r\n");
        writeAscii(body, "--" + boundary + "\r\n");
        writeAscii(
                body,
                "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n" + "Content-Type: "
                        + contentType + "\r\n\r\n");
        body.write(content);
        writeAscii(body, "\r\n--" + boundary + "--\r\n");

        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url(path)))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
        return send(request, bearerToken);
    }

    protected HttpResponse<byte[]> download(String url) throws Exception {
        return HTTP.send(
                HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    protected HttpResponse<byte[]> getBytes(String path, String bearerToken) throws Exception {
        HttpRequest.Builder request =
                HttpRequest.newBuilder(URI.create(url(path))).GET();
        if (bearerToken != null) {
            request.header("Authorization", "Bearer " + bearerToken);
        }
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private static void writeAscii(ByteArrayOutputStream body, String text) throws IOException {
        body.write(text.getBytes(StandardCharsets.US_ASCII));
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

    protected String token(UUID subject, String email, String role, Instant authTime, Instant expiresAt)
            throws Exception {
        return token(ISSUER, subject, email, role, authTime, expiresAt);
    }

    protected String token(String issuer, UUID subject, String email, String role, Instant expiresAt) throws Exception {
        return token(issuer, subject, email, role, Instant.now(), expiresAt);
    }

    protected String token(String issuer, UUID subject, String email, String role, Instant authTime, Instant expiresAt)
            throws Exception {
        return sign(claims(issuer, subject, email, role, authTime, expiresAt, null, null));
    }

    /**
     * Токен с {@code given_name}/{@code family_name}: так Keycloak отдаёт имя зарегистрированного
     * клиента. Нужен, чтобы проверить расхождение claims и профиля банка.
     */
    protected String tokenWithName(UUID subject, String email, String role, String givenName, String familyName)
            throws Exception {
        Instant now = Instant.now();
        return sign(claims(ISSUER, subject, email, role, now, now.plusSeconds(300), givenName, familyName));
    }

    private static JWTClaimsSet claims(
            String issuer,
            UUID subject,
            String email,
            String role,
            Instant authTime,
            Instant expiresAt,
            String givenName,
            String familyName) {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(subject.toString())
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(expiresAt))
                .claim("email", email)
                .claim("realm_access", Map.of("roles", List.of(role)))
                .claim("auth_time", authTime.getEpochSecond());
        if (givenName != null) {
            claims.claim("given_name", givenName);
        }
        if (familyName != null) {
            claims.claim("family_name", familyName);
        }
        return claims.build();
    }

    private static String sign(JWTClaimsSet claims) throws JOSEException {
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
