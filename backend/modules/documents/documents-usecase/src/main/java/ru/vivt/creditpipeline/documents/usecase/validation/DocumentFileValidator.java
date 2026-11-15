package ru.vivt.creditpipeline.documents.usecase.validation;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import ru.vivt.creditpipeline.documents.api.DocumentLimits;
import ru.vivt.creditpipeline.documents.api.error.DocumentTooLargeException;
import ru.vivt.creditpipeline.documents.api.error.UnsupportedMediaTypeException;
import ru.vivt.creditpipeline.documents.usecase.result.ValidatedFile;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/**
 * Проверяет файл до записи в MinIO: размер не больше 10 МБ и содержимое PDF/JPEG/PNG.
 *
 * <p>Тип определяется по сигнатуре байтов, а не по {@code Content-Type} от клиента:
 * иначе расширение и MIME в БД можно подделать.
 */
public class DocumentFileValidator {

    private static final byte[] PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    public ValidatedFile validate(String originalFileName, byte[] content) {
        if (content == null || content.length == 0) {
            throw new FieldValidationException(Map.of("file", "Файл пуст"));
        }
        if (content.length > DocumentLimits.MAX_SIZE_BYTES) {
            throw new DocumentTooLargeException();
        }

        ImageType type = detect(content);
        String fileName = sanitize(originalFileName);
        return new ValidatedFile(fileName, type.mimeType, type.extension, content.length);
    }

    /** Расширение по сохранённому MIME: нужно при копировании документа профиля. */
    public static String extensionForMimeType(String mimeType) {
        return switch (mimeType) {
            case "application/pdf" -> "pdf";
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> "bin";
        };
    }

    private static ImageType detect(byte[] content) {
        if (startsWith(content, PDF)) {
            return new ImageType("application/pdf", "pdf");
        }
        if (startsWith(content, JPEG)) {
            return new ImageType("image/jpeg", "jpg");
        }
        if (startsWith(content, PNG)) {
            return new ImageType("image/png", "png");
        }
        throw new UnsupportedMediaTypeException();
    }

    private static boolean startsWith(byte[] content, byte[] signature) {
        if (content.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if (content[index] != signature[index]) {
                return false;
            }
        }
        return true;
    }

    private static String sanitize(String originalFileName) {
        String name = originalFileName == null ? "" : originalFileName;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.trim();
        if (name.isEmpty()) {
            name = "document";
        }
        return name.length() <= 255 ? name : name.substring(name.length() - 255);
    }

    private record ImageType(String mimeType, String extension) {}
}
