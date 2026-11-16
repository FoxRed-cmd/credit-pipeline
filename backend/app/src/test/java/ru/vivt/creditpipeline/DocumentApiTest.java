package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Документы заявки: загрузка в MinIO, проверка MIME и размера, presigned-ссылки, удаление,
 * автопроверка комплектности и запуск конвейера (тикет 05).
 */
class DocumentApiTest extends ApiIntegrationTest {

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

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void uploadStoresObjectUnderApplicationKeyAndReturnsWorkingPresignedLink() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);
        byte[] pdf = pdfBytes("паспорт");

        var response = upload(token, applicationId, "PASSPORT", "passport.pdf", "application/pdf", pdf);

        assertThat(response.statusCode()).isEqualTo(201);
        long documentId = ((Number) JsonPath.read(response.body(), "$.id")).longValue();
        assertThat((String) JsonPath.read(response.body(), "$.docType")).isEqualTo("PASSPORT");
        assertThat((String) JsonPath.read(response.body(), "$.fileName")).isEqualTo("passport.pdf");
        assertThat((String) JsonPath.read(response.body(), "$.mimeType")).isEqualTo("application/pdf");
        assertThat(((Number) JsonPath.read(response.body(), "$.sizeBytes")).longValue())
                .isEqualTo(pdf.length);
        assertThat((String) JsonPath.read(response.body(), "$.downloadUrl"))
                .contains("/applications/" + applicationId + "/")
                .contains("X-Amz-Signature");
        assertThat((String) JsonPath.read(response.body(), "$.downloadUrlExpiresAt"))
                .isNotBlank();

        String storageKey = jdbc.queryForObject(
                "select storage_key from documents.application_documents where id = ?", String.class, documentId);
        assertThat(storageKey).matches("applications/" + applicationId + "/[0-9a-f-]{36}\\.pdf");

        var downloaded = download((String) JsonPath.read(response.body(), "$.downloadUrl"));
        assertThat(downloaded.statusCode()).isEqualTo(200);
        assertThat(downloaded.body()).isEqualTo(pdf);

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((List<?>) JsonPath.read(card.body(), "$.documents")).hasSize(1);
        assertThat(((Number) JsonPath.read(card.body(), "$.documents[0].id")).longValue())
                .isEqualTo(documentId);
    }

    @Test
    void mimeIsDetectedFromContentAndKeyUsesItsExtension() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);

        var response = upload(token, applicationId, "OTHER", "scan.txt", "text/plain", new byte[] {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01, 0x02
        });

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat((String) JsonPath.read(response.body(), "$.mimeType")).isEqualTo("image/jpeg");
        long documentId = ((Number) JsonPath.read(response.body(), "$.id")).longValue();
        String storageKey = jdbc.queryForObject(
                "select storage_key from documents.application_documents where id = ?", String.class, documentId);
        assertThat(storageKey).endsWith(".jpg");
    }

    @Test
    void unsupportedContentIsRejectedBeforeStorage() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);

        var response = upload(
                token,
                applicationId,
                "PASSPORT",
                "notes.txt",
                "text/plain",
                "просто текст".getBytes(StandardCharsets.UTF_8));

        assertThat(response.statusCode()).isEqualTo(415);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/unsupported-media-type");
        assertThat(countDocuments(applicationId)).isZero();
    }

    @Test
    void fileLargerThanTenMegabytesIsRejectedWith413() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);
        byte[] tooLarge = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy("%PDF-".getBytes(StandardCharsets.US_ASCII), 0, tooLarge, 0, 5);

        var response = upload(token, applicationId, "PASSPORT", "big.pdf", "application/pdf", tooLarge);

        assertThat(response.statusCode()).isEqualTo(413);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/document-too-large");
        assertThat(countDocuments(applicationId)).isZero();
    }

    @Test
    void emptyFileIsRejectedAsValidationError() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);

        var response = upload(token, applicationId, "PASSPORT", "empty.pdf", "application/pdf", new byte[0]);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/validation-failed");
    }

    @Test
    void uploadIsForbiddenAfterDecisionAndInTerminalStatuses() throws Exception {
        String token = clientWithProfile();
        long approved = draft(token);
        long rejected = draft(token);
        forceStatus(approved, "APPROVED");
        forceStatus(rejected, "REJECTED");

        for (long applicationId : List.of(approved, rejected)) {
            var response = upload(token, applicationId, "PASSPORT", "passport.pdf", "application/pdf", pdfBytes("x"));
            assertThat(response.statusCode()).isEqualTo(409);
            assertThat((String) JsonPath.read(response.body(), "$.type"))
                    .isEqualTo("/errors/invalid-status-transition");
        }
        assertThat(countDocuments(approved)).isZero();
        assertThat(countDocuments(rejected)).isZero();
    }

    @Test
    void uploadIsAllowedInEveryPipelineStatusBeforeDecision() throws Exception {
        String token = clientWithProfile();

        for (String status : List.of("SUBMITTED", "DOCUMENT_CHECK", "UNDER_REVIEW")) {
            long applicationId = draft(token);
            forceStatus(applicationId, status);

            var response = upload(token, applicationId, "PASSPORT", "passport.pdf", "application/pdf", pdfBytes("x"));

            assertThat(response.statusCode())
                    .as("загрузка в статусе %s", status)
                    .isEqualTo(201);
            assertThat(countDocuments(applicationId)).isEqualTo(1);
        }
    }

    @Test
    void foreignClientCannotUploadReadOrDelete() throws Exception {
        String owner = clientWithProfile();
        String stranger = clientWithProfile();
        long applicationId = draft(owner);
        long documentId = uploadId(owner, applicationId, "PASSPORT", pdfBytes("паспорт"));

        var uploadResponse =
                upload(stranger, applicationId, "PASSPORT", "passport.pdf", "application/pdf", pdfBytes("x"));
        assertThat(uploadResponse.statusCode()).isEqualTo(404);
        assertThat(get("/api/v1/applications/" + applicationId + "/documents/" + documentId, stranger)
                        .statusCode())
                .isEqualTo(404);
        assertThat(delete("/api/v1/applications/" + applicationId + "/documents/" + documentId, stranger)
                        .statusCode())
                .isEqualTo(404);
        assertThat(countDocuments(applicationId)).isEqualTo(1);
    }

    @Test
    void officerAndAdminMayReadButNotUpload() throws Exception {
        String owner = clientWithProfile();
        long applicationId = needsDocuments(owner);
        long documentId = uploadId(owner, applicationId, "PASSPORT", pdfBytes("паспорт"));
        String officer = token("OFFICER");

        var read = get("/api/v1/applications/" + applicationId + "/documents/" + documentId, officer);
        assertThat(read.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(read.body(), "$.docType")).isEqualTo("PASSPORT");
        assertThat(get("/api/v1/applications/" + applicationId + "/documents/" + documentId, token("ADMIN"))
                        .statusCode())
                .isEqualTo(200);

        var upload = upload(officer, applicationId, "PASSPORT", "passport.pdf", "application/pdf", pdfBytes("x"));
        assertThat(upload.statusCode()).isEqualTo(403);
        assertThat(delete("/api/v1/applications/" + applicationId + "/documents/" + documentId, officer)
                        .statusCode())
                .isEqualTo(403);
    }

    @Test
    void documentIsDeletedInDraftAndNeedsDocumentsOnly() throws Exception {
        String token = clientWithProfile();

        long draftId = draft(token);
        long draftDocument = uploadId(token, draftId, "PASSPORT", pdfBytes("паспорт"));
        assertThat(delete("/api/v1/applications/" + draftId + "/documents/" + draftDocument, token)
                        .statusCode())
                .isEqualTo(204);
        assertThat(countDocuments(draftId)).isZero();
        assertThat(get("/api/v1/applications/" + draftId + "/documents/" + draftDocument, token)
                        .statusCode())
                .isEqualTo(404);

        long applicationIdNeedingDocuments = needsDocuments(token);
        long requestedDocument = uploadId(token, applicationIdNeedingDocuments, "PASSPORT", pdfBytes("паспорт"));
        assertThat(delete(
                                "/api/v1/applications/" + applicationIdNeedingDocuments + "/documents/"
                                        + requestedDocument,
                                token)
                        .statusCode())
                .isEqualTo(204);

        long submitted = draft(token);
        long submittedDocument = uploadId(token, submitted, "PASSPORT", pdfBytes("паспорт"));
        forceStatus(submitted, "SUBMITTED");
        var forbidden = delete("/api/v1/applications/" + submitted + "/documents/" + submittedDocument, token);
        assertThat(forbidden.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(forbidden.body(), "$.type")).isEqualTo("/errors/invalid-status-transition");
        assertThat(countDocuments(submitted)).isEqualTo(1);
    }

    @Test
    void submitWithoutDocumentsIsRejectedBeforePipelineAndListsMissingTypes() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);

        var submit = post("/api/v1/applications/" + applicationId + "/submit", token, "");

        assertThat(submit.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(submit.body(), "$.type")).isEqualTo("/errors/documents-required");
        assertThat((String) JsonPath.read(submit.body(), "$.detail"))
                .contains("паспорт", "подтверждение дохода", "подтверждение занятости");
        assertThat((List<String>) JsonPath.read(submit.body(), "$.missingDocuments"))
                .containsExactly("PASSPORT", "INCOME_PROOF", "EMPLOYMENT_PROOF");

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((String) JsonPath.read(card.body(), "$.status")).isEqualTo("DRAFT");
        assertThat(JsonPath.<List<String>>read(card.body(), "$.history[*].event"))
                .containsExactly("created");
        assertThat(jdbc.queryForObject(
                        "select count(*) from pipeline.workflow_commands where application_id = ?",
                        Integer.class,
                        applicationId))
                .isZero();
    }

    @Test
    void profileDocumentsAreReusedInApplicationAsCopies() throws Exception {
        String token = clientWithProfile();
        long profilePassport = uploadProfile(token, "PASSPORT", pdfBytes("паспорт профиля"));
        long profileIncome = uploadProfile(token, "INCOME_PROOF", pdfBytes("доход профиля"));

        var library = get("/api/v1/me/documents", token);
        assertThat(library.statusCode()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(library.body(), "$")).hasSize(2);
        assertThat((String) JsonPath.read(library.body(), "$[0].downloadUrl")).contains("X-Amz-Signature");

        long applicationId = draft(token);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);

        String body = "{\"documentIds\":[" + profilePassport + "," + profileIncome + "]}";
        var attach = post("/api/v1/applications/" + applicationId + "/documents/from-profile", token, body);
        assertThat(attach.statusCode()).isEqualTo(201);
        assertThat((List<?>) JsonPath.read(attach.body(), "$")).hasSize(2);

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat(JsonPath.<List<String>>read(card.body(), "$.documents[*].docType"))
                .containsExactlyInAnyOrder("PASSPORT", "INCOME_PROOF");
        assertThat(JsonPath.<List<Number>>read(card.body(), "$.documents[*].sourceProfileDocumentId").stream()
                        .map(Number::longValue)
                        .toList())
                .containsExactlyInAnyOrder(profilePassport, profileIncome);

        // Повторный выбор уже приложенного документа не создаёт дубликат.
        var again = post(
                "/api/v1/applications/" + applicationId + "/documents/from-profile",
                token,
                "{\"documentIds\":[" + profilePassport + "]}");
        assertThat(again.statusCode()).isEqualTo(201);
        assertThat((List<?>) JsonPath.read(again.body(), "$")).isEmpty();
        assertThat(countDocuments(applicationId)).isEqualTo(2);
    }

    @Test
    void profileUploadUsesTheSameMimeAndSizeChecks() throws Exception {
        String token = clientWithProfile();

        var unsupported = postMultipart(
                "/api/v1/me/documents",
                token,
                "PASSPORT",
                "notes.txt",
                "text/plain",
                "просто текст".getBytes(StandardCharsets.UTF_8));
        assertThat(unsupported.statusCode()).isEqualTo(415);
        assertThat((String) JsonPath.read(unsupported.body(), "$.type")).isEqualTo("/errors/unsupported-media-type");

        byte[] tooLarge = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy("%PDF-".getBytes(StandardCharsets.US_ASCII), 0, tooLarge, 0, 5);
        var large = postMultipart("/api/v1/me/documents", token, "PASSPORT", "big.pdf", "application/pdf", tooLarge);
        assertThat(large.statusCode()).isEqualTo(413);
        assertThat((String) JsonPath.read(large.body(), "$.type")).isEqualTo("/errors/document-too-large");

        assertThat((List<?>) JsonPath.read(get("/api/v1/me/documents", token).body(), "$"))
                .isEmpty();
    }

    @Test
    void lockedProfileStillAllowsUploadToPersonalLibrary() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "locked-upload-" + subject + "@example.com";
        String token = token(subject, email, "CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        jdbc.update(
                "update clients.clients set profile_locked_at = now() where user_id = "
                        + "(select id from accounts.users where email = ?)",
                email);

        var uploaded = postMultipart(
                "/api/v1/me/documents",
                token,
                "PASSPORT",
                "passport.pdf",
                "application/pdf",
                pdfBytes("паспорт после замка"));

        assertThat(uploaded.statusCode()).isEqualTo(201);
        assertThat((List<?>) JsonPath.read(get("/api/v1/me/documents", token).body(), "$"))
                .hasSize(1);
    }

    @Test
    void deletedProfileDocumentDoesNotBreakAnAttachedCopy() throws Exception {
        String token = clientWithProfile();
        long profileDocumentId = uploadProfile(token, "PASSPORT", pdfBytes("паспорт профиля"));
        String downloadUrl = JsonPath.read(get("/api/v1/me/documents", token).body(), "$[0].downloadUrl");

        long applicationId = draft(token);
        assertThat(post(
                                "/api/v1/applications/" + applicationId + "/documents/from-profile",
                                token,
                                "{\"documentIds\":[" + profileDocumentId + "]}")
                        .statusCode())
                .isEqualTo(201);

        assertThat(delete("/api/v1/me/documents/" + profileDocumentId, token).statusCode())
                .isEqualTo(204);
        assertThat((List<?>) JsonPath.read(get("/api/v1/me/documents", token).body(), "$"))
                .isEmpty();

        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat((List<?>) JsonPath.read(card.body(), "$.documents")).hasSize(1);
        String copyUrl = JsonPath.read(card.body(), "$.documents[0].downloadUrl");
        assertThat(copyUrl).isNotEqualTo(downloadUrl);
        var downloaded = download(copyUrl);
        assertThat(downloaded.statusCode()).isEqualTo(200);
        assertThat(downloaded.body()).isEqualTo(pdfBytes("паспорт профиля"));
    }

    @Test
    void attachingUnknownProfileDocumentReturnsNotFound() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);

        var response = post(
                "/api/v1/applications/" + applicationId + "/documents/from-profile",
                token,
                "{\"documentIds\":[999999]}");
        assertThat(response.statusCode()).isEqualTo(404);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/not-found");
        assertThat(countDocuments(applicationId)).isZero();
    }

    @Test
    void lastMissingDocumentTriggersResubmitAndScoring() throws Exception {
        String token = clientWithProfile();
        long applicationId = needsDocuments(token);

        assertThat(upload(token, applicationId, "PASSPORT", "passport.pdf", "application/pdf", pdfBytes("p"))
                        .statusCode())
                .isEqualTo(201);
        assertThat(status(applicationId, token)).isEqualTo("NEEDS_DOCUMENTS");
        assertThat(upload(token, applicationId, "INCOME_PROOF", "income.pdf", "application/pdf", pdfBytes("i"))
                        .statusCode())
                .isEqualTo(201);
        assertThat(status(applicationId, token)).isEqualTo("NEEDS_DOCUMENTS");

        assertThat(upload(token, applicationId, "EMPLOYMENT_PROOF", "employment.pdf", "application/pdf", pdfBytes("e"))
                        .statusCode())
                .isEqualTo(201);

        runPipeline(applicationId);

        assertThat(status(applicationId, token)).isEqualTo("UNDER_REVIEW");
        var card = get("/api/v1/applications/" + applicationId, token);
        List<String> events = JsonPath.read(card.body(), "$.history[*].event");
        assertThat(events).endsWith("resubmit", "autoCheck", "startScoring", "referToOfficer");
        assertThat((List<String>) JsonPath.read(card.body(), "$.allowedOperations"))
                .containsExactly("uploadDocuments");
    }

    @Test
    void submitWithCompletePackageStartsScoringImmediately() throws Exception {
        String token = clientWithProfile();
        long applicationId = draft(token);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        uploadId(token, applicationId, "PASSPORT", pdfBytes("p"));
        uploadId(token, applicationId, "INCOME_PROOF", pdfBytes("i"));
        uploadId(token, applicationId, "EMPLOYMENT_PROOF", pdfBytes("e"));

        var submit = post("/api/v1/applications/" + applicationId + "/submit", token, "");

        assertThat(submit.statusCode()).isEqualTo(202);
        runPipeline(applicationId);
        assertThat((String) JsonPath.read(submit.body(), "$.status")).isEqualTo("SUBMITTED");
        assertThat(JsonPath.<List<String>>read(
                        get("/api/v1/applications/" + applicationId, token).body(), "$.history[*].event"))
                .endsWith("submit", "autoCheck", "startScoring", "referToOfficer");
    }

    private String clientWithProfile() throws Exception {
        String token = token("CLIENT");
        assertThat(put("/api/v1/me/profile", token, clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        return token;
    }

    private long draft(String token) throws Exception {
        var response = post("/api/v1/applications", token, NEW_APPLICATION);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }

    private long needsDocuments(String token) throws Exception {
        long applicationId = draft(token);
        assertThat(put("/api/v1/applications/" + applicationId + "/profile", token, BORROWER_PROFILE)
                        .statusCode())
                .isEqualTo(200);
        // Заявка в этом статусе после ручного запроса документов специалистом.
        forceStatus(applicationId, "NEEDS_DOCUMENTS");
        return applicationId;
    }

    private long uploadProfile(String token, String docType, byte[] content) throws Exception {
        var response = postMultipart(
                "/api/v1/me/documents",
                token,
                docType,
                "profile-" + docType.toLowerCase() + ".pdf",
                "application/pdf",
                content);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }

    private long uploadId(String token, long applicationId, String docType, byte[] content) throws Exception {
        var response =
                upload(token, applicationId, docType, docType.toLowerCase() + ".pdf", "application/pdf", content);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }

    private HttpResponse<String> upload(
            String token, long applicationId, String docType, String fileName, String contentType, byte[] content)
            throws Exception {
        return postMultipart(
                "/api/v1/applications/" + applicationId + "/documents", token, docType, fileName, contentType, content);
    }

    private String status(long applicationId, String token) throws Exception {
        var card = get("/api/v1/applications/" + applicationId, token);
        assertThat(card.statusCode()).isEqualTo(200);
        return JsonPath.read(card.body(), "$.status");
    }

    private int countDocuments(long applicationId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from documents.application_documents where application_id = ?",
                Integer.class,
                applicationId);
        return count == null ? 0 : count;
    }

    private void forceStatus(long applicationId, String status) {
        jdbc.update(
                "update applications.credit_applications set status = ?, "
                        + "approval_expires_at = case when ? = 'APPROVED' then ? else approval_expires_at end "
                        + "where id = ?",
                status,
                status,
                OffsetDateTime.now().plusDays(14),
                applicationId);
    }

    private static byte[] pdfBytes(String text) {
        return ("%PDF-1.7\n" + text).getBytes(StandardCharsets.UTF_8);
    }
}
