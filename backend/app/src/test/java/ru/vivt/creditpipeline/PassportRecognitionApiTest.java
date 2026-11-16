package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import com.jayway.jsonpath.JsonPath;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException;
import ru.vivt.creditpipeline.documents.usecase.port.out.PassportOcr;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Распознавание паспорта (тикет 09): Tesseract на хосте нет, поэтому порт подменён
 * заглушкой, а проверяются HTTP-контракт, права, замок профиля и разбор текста.
 */
class PassportRecognitionApiTest extends ApiIntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 9, 9, 9};
    private static final byte[] PDF = "%PDF-1.7\nпаспорт".getBytes(StandardCharsets.UTF_8);

    private static final List<String> PASSPORT_TEXT = List.of(
            "Фамилия ИВАНОВ",
            "Имя ИВАН",
            "Отчество ИВАНОВИЧ",
            "Дата рождения 01.01.1990",
            "Серия 4509",
            "Номер 123456");

    @MockitoBean
    private PassportOcr passportOcr;

    @Test
    void recognizesOwnPassportAndNormalizesFields() throws Exception {
        Session client = newClient();
        long documentId = upload(client.token(), "PASSPORT", "passport.png", "image/png", PNG);
        given(passportOcr.readText(any())).willReturn(PASSPORT_TEXT);

        HttpResponse<String> response = recognize(client, documentId);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(response.body(), "$.lastName")).isEqualTo("Иванов");
        assertThat((String) JsonPath.read(response.body(), "$.firstName")).isEqualTo("Иван");
        assertThat((String) JsonPath.read(response.body(), "$.middleName")).isEqualTo("Иванович");
        assertThat((String) JsonPath.read(response.body(), "$.birthDate")).isEqualTo("1990-01-01");
        assertThat((String) JsonPath.read(response.body(), "$.passportSeries")).isEqualTo("4509");
        assertThat((String) JsonPath.read(response.body(), "$.passportNumber")).isEqualTo("123456");
        assertThat((Boolean) JsonPath.read(response.body(), "$.confident")).isTrue();
        // Наружу отдаются только поля, ссылки на файл в ответе нет.
        assertThat(response.body()).doesNotContain("X-Amz-Signature").doesNotContain("downloadUrl");
    }

    @Test
    void partialRecognitionIsReturnedWithoutInventingFields() throws Exception {
        Session client = newClient();
        long documentId = upload(client.token(), "PASSPORT", "mrz.png", "image/png", PNG);
        given(passportOcr.readText(any()))
                .willReturn(List.of(
                        "P<RUSIVANOV<<IVAN<IVANOVICH" + "<".repeat(17),
                        "450912345" + "5" + "RUS" + "900101" + "1" + "M" + "300101" + "5" + "<".repeat(16)));

        HttpResponse<String> response = recognize(client, documentId);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(response.body(), "$.lastName")).isEqualTo("Ivanov");
        assertThat((String) JsonPath.read(response.body(), "$.birthDate")).isEqualTo("1990-01-01");
        assertThat((Boolean) JsonPath.read(response.body(), "$.confident")).isFalse();
        assertThat(JsonPath.<Object>read(response.body(), "$.passportSeries")).isNull();
        assertThat(JsonPath.<Object>read(response.body(), "$.passportNumber")).isNull();
    }

    @Test
    void garbageScanAnswers422InsteadOf500() throws Exception {
        Session client = newClient();
        long documentId = upload(client.token(), "PASSPORT", "blur.png", "image/png", PNG);
        given(passportOcr.readText(any())).willReturn(List.of("###", "ничего не видно", "Серия 12"));

        HttpResponse<String> response = recognize(client, documentId);

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/passport-not-recognized");
        assertThat(((Number) JsonPath.read(response.body(), "$.status")).intValue())
                .isEqualTo(422);
    }

    @Test
    void missingOcrEngineAnswers422() throws Exception {
        Session client = newClient();
        long documentId = upload(client.token(), "PASSPORT", "scan.png", "image/png", PNG);
        given(passportOcr.readText(any())).willThrow(new PassportNotRecognizedException());

        HttpResponse<String> response = recognize(client, documentId);

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/passport-not-recognized");
    }

    @Test
    void foreignDocumentIsNotFound() throws Exception {
        Session owner = newClient();
        Session stranger = newClient();
        long documentId = upload(owner.token(), "PASSPORT", "passport.png", "image/png", PNG);
        given(passportOcr.readText(any())).willReturn(PASSPORT_TEXT);

        HttpResponse<String> response = recognize(stranger, documentId);

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/not-found");
    }

    @Test
    void lockedProfileCannotRecognize() throws Exception {
        Session client = newClient();
        assertThat(put("/api/v1/me/profile", client.token(), clientProfileJson(nextPassportNumber()))
                        .statusCode())
                .isEqualTo(200);
        jdbc.update("update clients.clients set profile_locked_at = now() where id = ?", clientId(client.email()));
        long documentId = upload(client.token(), "PASSPORT", "passport.png", "image/png", PNG);

        HttpResponse<String> response = recognize(client, documentId);

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/profile-locked");
    }

    @Test
    void nonPassportDocumentIsRejected() throws Exception {
        Session client = newClient();
        long documentId = upload(client.token(), "INCOME_PROOF", "income.png", "image/png", PNG);
        given(passportOcr.readText(any())).willReturn(PASSPORT_TEXT);

        HttpResponse<String> response = recognize(client, documentId);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/validation-failed");
        assertThat((String) JsonPath.read(response.body(), "$.errors[0].field")).isEqualTo("docId");
    }

    @Test
    void pdfPassportIsUnsupportedMedia() throws Exception {
        Session client = newClient();
        long documentId = upload(client.token(), "PASSPORT", "passport.pdf", "application/pdf", PDF);
        given(passportOcr.readText(any())).willReturn(PASSPORT_TEXT);

        HttpResponse<String> response = recognize(client, documentId);

        assertThat(response.statusCode()).isEqualTo(415);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/unsupported-media-type");
    }

    @Test
    void officerCannotRecognize() throws Exception {
        Session client = newClient();
        long documentId = upload(client.token(), "PASSPORT", "passport.png", "image/png", PNG);
        Session officer = new Session(
                token(UUID.randomUUID(), "officer-" + UUID.randomUUID() + "@example.com", "OFFICER"),
                "officer@example.com");

        HttpResponse<String> response = recognize(officer, documentId);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat((String) JsonPath.read(response.body(), "$.type")).isEqualTo("/errors/forbidden");
    }

    private record Session(String token, String email) {}

    private Session newClient() throws Exception {
        UUID subject = UUID.randomUUID();
        String email = "ocr-" + subject + "@example.com";
        return new Session(token(subject, email, "CLIENT"), email);
    }

    private HttpResponse<String> recognize(Session client, long documentId) throws Exception {
        return post("/api/v1/me/documents/" + documentId + "/recognize", client.token(), "");
    }

    private long upload(String token, String docType, String fileName, String contentType, byte[] content)
            throws Exception {
        HttpResponse<String> response =
                postMultipart("/api/v1/me/documents", token, docType, fileName, contentType, content);
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }

    private long clientId(String email) {
        return jdbc.queryForObject(
                "select c.id from clients.clients c join accounts.users u on u.id = c.user_id where u.email = ?",
                Long.class,
                email);
    }
}
