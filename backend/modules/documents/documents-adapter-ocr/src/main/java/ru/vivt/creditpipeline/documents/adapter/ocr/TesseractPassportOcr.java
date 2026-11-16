package ru.vivt.creditpipeline.documents.adapter.ocr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.documents.adapter.ocr.config.TesseractOcrProperties;
import ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException;
import ru.vivt.creditpipeline.documents.usecase.port.out.PassportOcr;

/**
 * Распознаёт текст паспорта локальным Tesseract: скан пишется во временный файл, команда
 * читает только его, во внешние сервисы ничего не уходит.
 *
 * <p>Бинарь проверяется не на старте, а при первом вызове: на машине разработчика и в
 * тестах Tesseract может отсутствовать, и это ошибка распознавания ({@code 422
 * /errors/passport-not-recognized}), а не падение приложения. Русский и английский
 * языковые пакеты есть только в образе бэкенда.
 */
@Component
public class TesseractPassportOcr implements PassportOcr {

    /** MRZ и подписи российского паспорта: кириллица плюс латиница для машиночитаемой зоны. */
    private static final String LANGUAGES = "rus+eng";

    private final TesseractOcrProperties properties;

    public TesseractPassportOcr(TesseractOcrProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<String> readText(byte[] content) {
        if (content == null || content.length == 0) {
            throw new PassportNotRecognizedException();
        }
        Path image = null;
        Path text = null;
        try {
            image = Files.createTempFile("passport-scan-", ".img");
            text = Files.createTempFile("passport-text-", ".txt");
            Files.write(image, content);

            Process process = new ProcessBuilder(
                            properties.commandOrDefault(),
                            image.toAbsolutePath().toString(),
                            "stdout",
                            "-l",
                            LANGUAGES,
                            "--psm",
                            "6")
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectOutput(text.toFile())
                    .start();
            process.getOutputStream().close();

            if (!process.waitFor(properties.timeoutOrDefault().toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new PassportNotRecognizedException("Распознавание паспорта заняло слишком много времени");
            }
            if (process.exitValue() != 0) {
                throw new PassportNotRecognizedException();
            }
            return Files.readAllLines(text, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            // Команды нет в PATH или файл не читается: скан не распознан, а не 500.
            throw new PassportNotRecognizedException();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PassportNotRecognizedException();
        } finally {
            deleteQuietly(image);
            deleteQuietly(text);
        }
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Временный файл останется до очистки каталога; ошибка удаления не влияет на ответ.
        }
    }
}
