package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Сброс проверки документов при изменении набора (ADR 0024, тикет 05): добавление, удаление
 * и замена обязательного файла сбрасывают проверку, {@code OTHER} и повторная загрузка того же
 * файла — нет; замок профиля остаётся, автоодобрение отключается сразу.
 */
class DocumentVerificationResetApiTest extends ApiIntegrationTest {

    /** Первый тест в JVM поднимает контекст и контейнеры; токен на 5 минут успевает истечь. */
    private static final Instant LONG_TOKEN = Instant.now().plusSeconds(3600);

    private static final String APPLICATION = """
            { "amount": 450000.00, "termMonths": 36, "purpose": "Ремонт квартиры" }
            """;

    private static final String LARGE_APPLICATION = """
            { "amount": 5000000.00, "termMonths": 84, "purpose": "Покупка автомобиля" }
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

    private static final String HIGH_DEBT_PROFILE = """
            {
              "monthlyIncome": 10000.00,
              "incomeConfirmation": "DECLARED",
              "employmentType": "SELF_EMPLOYED",
              "employmentStartDate": "2024-01-01",
              "existingMonthlyPayments": 0
            }
            """;

    @Test
    void addingRequiredDocumentResetsVerificationButKeepsProfileLock() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        assertThat(decide(applicationId, "APPROVED").statusCode()).isEqualTo(200);

        var verified = me(client);
        assertThat((Object) JsonPath.read(verified.body(), "$.clientProfile.documentsVerifiedAt"))
                .isNotNull();
        assertThat((Boolean) JsonPath.read(verified.body(), "$.clientProfile.documentsCurrent"))
                .isTrue();
        OffsetDateTime verifiedAt = documentsVerifiedAt(client);
        OffsetDateTime lockedAt = profileLockedAt(client);
        assertThat(lockedAt).isNotNull();

        uploadProfile(client, "INCOME_PROOF", pdfBytes("новая справка о доходах"));

        var after = me(client);
        assertThat((Boolean) JsonPath.read(after.body(), "$.clientProfile.documentsCurrent"))
                .isFalse();
        assertThat((Object) JsonPath.read(after.body(), "$.clientProfile.documentsChangedAt"))
                .isNotNull();
        assertThat(documentsVerifiedAt(client)).isEqualTo(verifiedAt);
        assertThat(profileLockedAt(client)).isEqualTo(lockedAt);

        // Карточка специалиста показывает оба состояния: документы не проверены, профиль заблокирован.
        var card = get("/api/v1/applications/" + applicationId, officerToken());
        assertThat((Boolean) JsonPath.read(card.body(), "$.client.documentsCurrent"))
                .isFalse();
        assertThat((Object) JsonPath.read(card.body(), "$.client.documentsChangedAt"))
                .isNotNull();
        assertThat((Object) JsonPath.read(card.body(), "$.client.profileLockedAt"))
                .isNotNull();
    }

    @Test
    void deletingPassportResetsVerification() throws Exception {
        Session client = newClient();
        long passportId = uploadProfile(client, "PASSPORT", pdfBytes("паспорт"));
        verifyNow(client);
        assertThat(current(client)).isTrue();

        assertThat(delete("/api/v1/me/documents/" + passportId, client.token()).statusCode())
                .isEqualTo(204);

        assertThat(current(client)).isFalse();
        assertThat(documentsChangedAt(client)).isNotNull();
    }

    @Test
    void repeatedUploadOfTheSameFileKeepsVerification() throws Exception {
        Session client = newClient();
        byte[] passport = pdfBytes("паспорт");
        uploadProfile(client, "PASSPORT", passport);
        verifyNow(client);
        assertThat(current(client)).isTrue();

        uploadProfile(client, "PASSPORT", passport);

        assertThat(current(client)).isTrue();
        assertThat(documentsChangedAt(client)).isNull();
        assertThat(jdbc.queryForList(
                        "select content_sha256 from documents.profile_documents where user_id = ?",
                        String.class,
                        userId(client)))
                .hasSize(2)
                .allSatisfy(hash -> assertThat(hash).hasSize(64));
    }

    @Test
    void otherDocumentDoesNotResetVerification() throws Exception {
        Session client = newClient();
        verifyNow(client);
        assertThat(current(client)).isTrue();

        uploadProfile(client, "OTHER", pdfBytes("справка из банка"));

        assertThat(current(client)).isTrue();
        assertThat(documentsChangedAt(client)).isNull();
    }

    @Test
    void manualRejectionMarksDocumentsVerified() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        assertThat(decide(applicationId, "REJECTED").statusCode()).isEqualTo(200);

        assertThat(documentsVerifiedAt(client)).isNotNull();
        assertThat(current(client)).isTrue();
        assertThat(profileLockedAt(client)).isNotNull();
    }

    @Test
    void automaticRejectionDoesNotMarkDocumentsVerified() throws Exception {
        Session client = newClient();
        long applicationId = submitWithPackage(client, LARGE_APPLICATION, HIGH_DEBT_PROFILE);

        var card = get("/api/v1/applications/" + applicationId, client.token());
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("REJECTED");
        assertThat(documentsVerifiedAt(client)).isNull();
        assertThat(current(client)).isFalse();
    }

    @Test
    void autoApprovalStopsRightAfterTheDocumentSetChanges() throws Exception {
        Session client = newClient();
        long previous = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        forceStatus(previous, "ISSUED", OffsetDateTime.now().minusMonths(1));
        verifyNow(client);

        long approved = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);
        assertThat((String) JsonPath.read(
                        get("/api/v1/applications/" + approved, client.token()).body(), "$.status"))
                .isEqualTo("APPROVED");

        // Проверка ещё в пределах 12 месяцев, но набор изменился — автоодобрение выключается сразу.
        uploadProfile(client, "INCOME_PROOF", pdfBytes("обновлённая справка о доходах"));
        long referred = submitWithPackage(client, APPLICATION, BORROWER_PROFILE);

        var card = get("/api/v1/applications/" + referred, client.token());
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("UNDER_REVIEW");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .endsWith("referToOfficer");
    }

    private record Session(String token, String email, String passport) {}

    private Session newClient() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "reset-" + subject + "@example.com";
        String passport = nextPassportNumber();
        String token = token(subject, email, "CLIENT", LONG_TOKEN);
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(passport)).statusCode())
                .isEqualTo(200);
        return new Session(token, email, passport);
    }

    private String officerToken() throws Exception {
        return token(UUID.randomUUID(), "officer-" + UUID.randomUUID() + "@example.com", "OFFICER", LONG_TOKEN);
    }

    private long submitWithPackage(Session client, String applicationJson, String borrowerProfile) throws Exception {
        var created = post("/api/v1/applications", client.token(), applicationJson);
        assertThat(created.statusCode()).isEqualTo(201);
        long applicationId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client.token(), borrowerProfile)
                        .statusCode())
                .isEqualTo(200);
        for (String type : List.of("PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF")) {
            assertThat(postMultipart(
                                    "/api/v1/applications/" + applicationId + "/documents",
                                    client.token(),
                                    type,
                                    type.toLowerCase() + ".pdf",
                                    "application/pdf",
                                    pdfBytes(type))
                            .statusCode())
                    .isEqualTo(201);
        }
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client.token(), "")
                        .statusCode())
                .isEqualTo(202);
        runPipeline(applicationId);
        return applicationId;
    }

    private java.net.http.HttpResponse<String> decide(long applicationId, String decision) throws Exception {
        String body = "APPROVED".equals(decision) ? """
                {
                  "decision": "APPROVED",
                  "reason": "Документы проверены, доход подтверждён",
                  "approvedAmount": 450000.00,
                  "approvedTermMonths": 36
                }
                """ : """
                { "decision": "REJECTED", "reason": "Недостаточно подтверждённого дохода" }
                """;
        return post("/api/v1/applications/" + applicationId + "/decision", officerToken(), body);
    }

    private long uploadProfile(Session client, String docType, byte[] content) throws Exception {
        var response = postMultipart(
                "/api/v1/me/documents",
                client.token(),
                docType,
                "profile-" + docType.toLowerCase() + ".pdf",
                "application/pdf",
                content);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }

    /** Документы уже проверены специалистом: набор не менялся после проверки. */
    private void verifyNow(Session client) {
        jdbc.update(
                "update clients.clients set documents_verified_at = now(), documents_changed_at = null where id = ?",
                clientId(client));
    }

    private java.net.http.HttpResponse<String> me(Session client) throws Exception {
        var response = get("/api/v1/me", client.token());
        assertThat(response.statusCode()).isEqualTo(200);
        return response;
    }

    private boolean current(Session client) throws Exception {
        return JsonPath.read(me(client).body(), "$.clientProfile.documentsCurrent");
    }

    private OffsetDateTime documentsVerifiedAt(Session client) {
        return jdbc.queryForObject(
                "select documents_verified_at from clients.clients where id = ?",
                OffsetDateTime.class,
                clientId(client));
    }

    private OffsetDateTime documentsChangedAt(Session client) {
        return jdbc.queryForObject(
                "select documents_changed_at from clients.clients where id = ?",
                OffsetDateTime.class,
                clientId(client));
    }

    private OffsetDateTime profileLockedAt(Session client) {
        return jdbc.queryForObject(
                "select profile_locked_at from clients.clients where id = ?", OffsetDateTime.class, clientId(client));
    }

    private long clientId(Session client) {
        return jdbc.queryForObject(
                "select c.id from clients.clients c join accounts.users u on u.id = c.user_id where u.email = ?",
                Long.class,
                client.email());
    }

    private long userId(Session client) {
        return jdbc.queryForObject("select id from accounts.users where email = ?", Long.class, client.email());
    }

    private void forceStatus(long applicationId, String status, OffsetDateTime at) {
        jdbc.update(
                "update applications.credit_applications set status = ?, decided_at = ?, updated_at = ? where id = ?",
                status,
                at,
                at,
                applicationId);
    }

    private static byte[] pdfBytes(String text) {
        return ("%PDF-1.7\n" + text).getBytes(StandardCharsets.UTF_8);
    }
}
