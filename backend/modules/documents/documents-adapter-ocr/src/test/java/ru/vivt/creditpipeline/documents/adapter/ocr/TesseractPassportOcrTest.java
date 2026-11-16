package ru.vivt.creditpipeline.documents.adapter.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.vivt.creditpipeline.documents.adapter.ocr.config.TesseractOcrProperties;
import ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException;

/**
 * Адаптер Tesseract: на машине без бинаря приложение стартует, а вызов отвечает ошибкой
 * распознавания; при рабочей команде строки текста возвращаются как есть.
 */
class TesseractPassportOcrTest {

    private static final byte[] SCAN = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

    @TempDir
    Path temp;

    @Test
    void missingBinaryIsRecognitionErrorInsteadOfStartupFailure() {
        TesseractPassportOcr ocr =
                new TesseractPassportOcr(new TesseractOcrProperties("/nonexistent/tesseract", Duration.ofSeconds(5)));

        assertThatThrownBy(() -> ocr.readText(SCAN))
                .isInstanceOf(PassportNotRecognizedException.class)
                .hasMessageContaining("распознать");
    }

    @Test
    void emptyScanIsRecognitionError() {
        TesseractPassportOcr ocr = new TesseractPassportOcr(new TesseractOcrProperties("tesseract", null));

        assertThatThrownBy(() -> ocr.readText(new byte[0])).isInstanceOf(PassportNotRecognizedException.class);
    }

    @Test
    void returnsLinesPrintedByTheCommand() throws IOException {
        Path script = temp.resolve("fake-tesseract.sh");
        Files.writeString(script, "#!/bin/sh\necho 'Фамилия ИВАНОВ'\necho 'Имя ИВАН'\n", StandardCharsets.UTF_8);
        assertThat(script.toFile().setExecutable(true)).isTrue();
        TesseractPassportOcr ocr =
                new TesseractPassportOcr(new TesseractOcrProperties(script.toString(), Duration.ofSeconds(10)));

        List<String> lines = ocr.readText(SCAN);

        assertThat(lines).containsExactly("Фамилия ИВАНОВ", "Имя ИВАН");
    }

    @Test
    void failingCommandIsRecognitionError() throws IOException {
        Path script = temp.resolve("broken-tesseract.sh");
        Files.writeString(script, "#!/bin/sh\nexit 1\n", StandardCharsets.UTF_8);
        assertThat(script.toFile().setExecutable(true)).isTrue();
        TesseractPassportOcr ocr =
                new TesseractPassportOcr(new TesseractOcrProperties(script.toString(), Duration.ofSeconds(10)));

        assertThatThrownBy(() -> ocr.readText(SCAN)).isInstanceOf(PassportNotRecognizedException.class);
    }
}
