package ru.vivt.creditpipeline.documents.usecase.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.documents.api.DocumentLimits;
import ru.vivt.creditpipeline.documents.api.error.DocumentTooLargeException;
import ru.vivt.creditpipeline.documents.api.error.UnsupportedMediaTypeException;
import ru.vivt.creditpipeline.documents.usecase.result.ValidatedFile;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/** Проверка файла до записи в хранилище: пустой, слишком большой или не PDF/JPEG/PNG. */
class DocumentFileValidatorTest {

    private final DocumentFileValidator validator = new DocumentFileValidator();

    @Test
    void recognizesPdfJpegAndPngByContent() {
        ValidatedFile pdf = validator.validate("passport.pdf", pdfBytes());
        ValidatedFile jpeg = validator.validate("photo.jpg", jpegBytes());
        ValidatedFile png = validator.validate("scan.png", pngBytes());

        assertThat(pdf.mimeType()).isEqualTo("application/pdf");
        assertThat(pdf.extension()).isEqualTo("pdf");
        assertThat(jpeg.mimeType()).isEqualTo("image/jpeg");
        assertThat(jpeg.extension()).isEqualTo("jpg");
        assertThat(png.mimeType()).isEqualTo("image/png");
        assertThat(png.extension()).isEqualTo("png");
    }

    @Test
    void rejectsContentThatIsNotAnAllowedImageOrPdf() {
        assertThatThrownBy(() -> validator.validate("notes.txt", "просто текст".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(UnsupportedMediaTypeException.class);
    }

    @Test
    void rejectsFileLargerThanTenMegabytes() {
        byte[] content = new byte[(int) DocumentLimits.MAX_SIZE_BYTES + 1];

        assertThatThrownBy(() -> validator.validate("big.pdf", content)).isInstanceOf(DocumentTooLargeException.class);
    }

    @Test
    void rejectsEmptyFileAsValidationError() {
        assertThatThrownBy(() -> validator.validate("empty.pdf", new byte[0]))
                .isInstanceOf(FieldValidationException.class);
    }

    @Test
    void stripsDirectoriesFromFileName() {
        ValidatedFile file = validator.validate("../../etc/passwd.pdf", pdfBytes());

        assertThat(file.fileName()).isEqualTo("passwd.pdf");
    }

    static byte[] pdfBytes() {
        return "%PDF-1.7\nтестовый документ".getBytes(StandardCharsets.UTF_8);
    }

    static byte[] jpegBytes() {
        return new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 'J', 'F', 'I', 'F'};
    }

    static byte[] pngBytes() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0x00, 0x00, 0x00, 0x0D};
    }
}
