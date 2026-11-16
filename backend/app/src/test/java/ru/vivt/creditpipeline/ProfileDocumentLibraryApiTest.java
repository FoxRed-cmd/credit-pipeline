package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Документы, загруженные сразу в заявку, попадают в личную библиотеку клиента (ADR 0024,
 * тикет 06): при подаче и сразу при догрузке в {@code NEEDS_DOCUMENTS}. Идентичный файл не
 * дублируется, другая версия добавляется рядом, копия в заявке живёт независимо.
 */
class ProfileDocumentLibraryApiTest extends ApiIntegrationTest {

    /** Первый тест в JVM поднимает контекст и контейнеры; токен на 5 минут успевает истечь. */
    private static final Instant LONG_TOKEN = Instant.now().plusSeconds(3600);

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

    private static final List<String> REQUIRED = List.of("PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF");

    @Test
    void submittedApplicationDocumentsAreCopiedToTheLibraryAndLinked() throws Exception {
        Session client = newClient();
        long applicationId = draftWithPackage(client, "паспорт", "доход", "занятость");

        var library = library(client);
        assertThat((List<?>) JsonPath.read(library.body(), "$")).hasSize(3);
        assertThat(JsonPath.<List<String>>read(library.body(), "$[*].docType"))
                .containsExactlyInAnyOrderElementsOf(REQUIRED);
        assertThat(jdbc.queryForObject(
                        "select count(*) from documents.application_documents "
                                + "where application_id = ? and source_profile_document_id is null",
                        Integer.class,
                        applicationId))
                .isZero();

        var card = get("/api/v1/applications/" + applicationId, client.token());
        assertThat((List<?>) JsonPath.read(card.body(), "$.documents")).hasSize(3);
        assertThat(JsonPath.<List<Number>>read(card.body(), "$.documents[*].sourceProfileDocumentId"))
                .extracting(Number::longValue)
                .hasSize(3);

        // Копия в библиотеке — тот же файл, но отдельный объект в хранилище.
        String applicationKey = jdbc.queryForObject(
                "select storage_key from documents.application_documents where application_id = ? and doc_type = 'PASSPORT'",
                String.class,
                applicationId);
        String libraryKey = jdbc.queryForObject(
                "select storage_key from documents.profile_documents where user_id = ? and doc_type = 'PASSPORT'",
                String.class,
                userId(client));
        assertThat(applicationKey).startsWith("applications/" + applicationId + "/");
        assertThat(libraryKey).startsWith("profiles/" + userId(client) + "/");
        assertThat(libraryKey).isNotEqualTo(applicationKey);
        assertThat(download(libraryDownloadUrl(client, "PASSPORT")).body()).isEqualTo(pdfBytes("паспорт"));

        assertThat(documentsChangedAt(client)).isNotNull();
    }

    @Test
    void identicalFileInAnotherApplicationIsNotDuplicated() throws Exception {
        Session client = newClient();
        draftWithPackage(client, "паспорт", "доход", "занятость");
        long passportId = libraryId(client, "PASSPORT");
        OffsetDateTime changedAt = documentsChangedAt(client);

        long second = draftWithPackage(client, "паспорт", "доход", "занятость");

        var library = library(client);
        assertThat((List<?>) JsonPath.read(library.body(), "$")).hasSize(3);
        assertThat(JsonPath.<List<String>>read(library.body(), "$[*].docType")).containsOnlyOnce("PASSPORT");
        assertThat(jdbc.queryForObject(
                        "select source_profile_document_id from documents.application_documents "
                                + "where application_id = ? and doc_type = 'PASSPORT'",
                        Long.class,
                        second))
                .isEqualTo(passportId);
        // Привязка идентичного файла не считается изменением набора.
        assertThat(documentsChangedAt(client)).isEqualTo(changedAt);
    }

    @Test
    void anotherVersionOfTheSameTypeIsAddedAlongsideTheOldOne() throws Exception {
        Session client = newClient();
        draftWithPackage(client, "старый паспорт", "доход", "занятость");
        long oldPassportId = libraryId(client, "PASSPORT");

        draftWithPackage(client, "новый паспорт", "доход", "занятость");

        var library = library(client);
        assertThat(JsonPath.<List<Number>>read(library.body(), "$[*].id"))
                .extracting(Number::longValue)
                .contains(oldPassportId)
                .hasSize(4);
        assertThat(JsonPath.<List<Number>>read(library.body(), "$[?(@.docType == 'PASSPORT')].id"))
                .hasSize(2);
    }

    @Test
    void documentUploadedWhileDocumentsAreRequestedIsCopiedImmediately() throws Exception {
        Session client = newClient();
        long applicationId = draft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client.token(), BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        forceStatus(applicationId, "NEEDS_DOCUMENTS");

        var uploaded = upload(client, applicationId, "INCOME_PROOF", pdfBytes("справка по запросу"));

        assertThat(uploaded.statusCode()).isEqualTo(201);
        assertThat((Object) JsonPath.read(uploaded.body(), "$.sourceProfileDocumentId"))
                .isNotNull();
        long libraryId = ((Number) JsonPath.read(uploaded.body(), "$.sourceProfileDocumentId")).longValue();
        assertThat(JsonPath.<List<Number>>read(library(client).body(), "$[*].id"))
                .extracting(Number::longValue)
                .containsExactly(libraryId);
        assertThat(documentsChangedAt(client)).isNotNull();
    }

    @Test
    void newDocumentFromApplicationResetsVerificationButIdenticalCopyDoesNot() throws Exception {
        Session client = newClient();
        draftWithPackage(client, "паспорт", "доход", "занятость");
        verifyNow(client);
        assertThat(current(client)).isTrue();

        // Тот же набор из другой заявки — проверка остаётся.
        draftWithPackage(client, "паспорт", "доход", "занятость");
        assertThat(current(client)).isTrue();
        assertThat(documentsChangedAt(client)).isNull();

        // Новая версия паспорта в третьей заявке — набор изменился.
        draftWithPackage(client, "паспорт после замены", "доход", "занятость");
        assertThat(current(client)).isFalse();
        assertThat(documentsChangedAt(client)).isNotNull();
    }

    @Test
    void deletingTheLibraryCopyDoesNotTouchTheApplication() throws Exception {
        Session client = newClient();
        long applicationId = draftWithPackage(client, "паспорт", "доход", "занятость");
        long passportId = libraryId(client, "PASSPORT");
        List<String> applicationDownloads = JsonPath.read(
                get("/api/v1/applications/" + applicationId, client.token()).body(),
                "$.documents[?(@.docType == 'PASSPORT')].downloadUrl");
        String applicationDownload = applicationDownloads.get(0);

        assertThat(delete("/api/v1/me/documents/" + passportId, client.token()).statusCode())
                .isEqualTo(204);

        assertThat(JsonPath.<List<String>>read(library(client).body(), "$[*].docType"))
                .containsExactlyInAnyOrder("INCOME_PROOF", "EMPLOYMENT_PROOF");
        var card = get("/api/v1/applications/" + applicationId, client.token());
        assertThat((List<?>) JsonPath.read(card.body(), "$.documents")).hasSize(3);
        assertThat(download(applicationDownload).body()).isEqualTo(pdfBytes("паспорт"));
    }

    @Test
    void duplicateUploadsInOneApplicationDoNotBreakSubmission() throws Exception {
        Session client = newClient();
        long applicationId = draft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client.token(), BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        upload(client, applicationId, "PASSPORT", pdfBytes("паспорт"));
        upload(client, applicationId, "PASSPORT", pdfBytes("паспорт"));
        upload(client, applicationId, "INCOME_PROOF", pdfBytes("доход"));
        upload(client, applicationId, "EMPLOYMENT_PROOF", pdfBytes("занятость"));

        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client.token(), "")
                        .statusCode())
                .isEqualTo(202);

        assertThat((List<?>) JsonPath.read(library(client).body(), "$")).hasSize(3);
        assertThat(JsonPath.<List<String>>read(library(client).body(), "$[*].docType"))
                .containsOnlyOnce("PASSPORT");
    }

    private record Session(String token, String email, String passport) {}

    private Session newClient() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "library-" + subject + "@example.com";
        String passport = nextPassportNumber();
        String token = token(subject, email, "CLIENT", LONG_TOKEN);
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(passport)).statusCode())
                .isEqualTo(200);
        return new Session(token, email, passport);
    }

    private long draft(Session client) throws Exception {
        var created = post("/api/v1/applications", client.token(), APPLICATION);
        assertThat(created.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(created.body(), "$.id")).longValue();
    }

    /** Черновик с полным пакетом загруженных прямо в заявку документов и успешной подачей. */
    private long draftWithPackage(Session client, String passport, String income, String employment) throws Exception {
        long applicationId = draft(client);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", client.token(), BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        upload(client, applicationId, "PASSPORT", pdfBytes(passport));
        upload(client, applicationId, "INCOME_PROOF", pdfBytes(income));
        upload(client, applicationId, "EMPLOYMENT_PROOF", pdfBytes(employment));
        assertThat(post("/api/v1/applications/" + applicationId + "/submit", client.token(), "")
                        .statusCode())
                .isEqualTo(202);
        return applicationId;
    }

    private HttpResponse<String> upload(Session client, long applicationId, String docType, byte[] content)
            throws Exception {
        var response = postMultipart(
                "/api/v1/applications/" + applicationId + "/documents",
                client.token(),
                docType,
                docType.toLowerCase() + ".pdf",
                "application/pdf",
                content);
        assertThat(response.statusCode())
                .as("загрузка %s в заявку %d", docType, applicationId)
                .isEqualTo(201);
        return response;
    }

    private HttpResponse<String> library(Session client) throws Exception {
        var response = get("/api/v1/me/documents", client.token());
        assertThat(response.statusCode()).isEqualTo(200);
        return response;
    }

    private long libraryId(Session client, String docType) throws Exception {
        List<Number> ids = JsonPath.read(library(client).body(), "$[?(@.docType == '" + docType + "')].id");
        return ids.get(0).longValue();
    }

    private String libraryDownloadUrl(Session client, String docType) throws Exception {
        List<String> urls = JsonPath.read(library(client).body(), "$[?(@.docType == '" + docType + "')].downloadUrl");
        return urls.get(0);
    }

    private boolean current(Session client) throws Exception {
        return JsonPath.read(get("/api/v1/me", client.token()).body(), "$.clientProfile.documentsCurrent");
    }

    /** Документы уже проверены специалистом: набор не менялся после проверки. */
    private void verifyNow(Session client) {
        jdbc.update(
                "update clients.clients set documents_verified_at = now(), documents_changed_at = null where id = ?",
                clientId(client));
    }

    private OffsetDateTime documentsChangedAt(Session client) {
        return jdbc.queryForObject(
                "select documents_changed_at from clients.clients where id = ?",
                OffsetDateTime.class,
                clientId(client));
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

    private void forceStatus(long applicationId, String status) {
        jdbc.update(
                "update applications.credit_applications set status = ?, updated_at = now() where id = ?",
                status,
                applicationId);
    }

    private static byte[] pdfBytes(String text) {
        return ("%PDF-1.7\n" + text).getBytes(StandardCharsets.UTF_8);
    }
}
