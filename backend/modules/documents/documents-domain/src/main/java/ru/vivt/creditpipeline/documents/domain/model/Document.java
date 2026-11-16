package ru.vivt.creditpipeline.documents.domain.model;

import java.time.OffsetDateTime;

/**
 * Метаданные файла, приложенного к заявке. Ссылки на заявку и пользователя хранятся
 * идентификаторами: это чужие модули, и документ не тянет их модели.
 *
 * <p>{@code sourceProfileDocumentId} заполнен у копии из личной библиотеки клиента:
 * так повторное подтягивание в ту же заявку не создаёт дубликат.
 */
public record Document(
        Long id,
        long applicationId,
        DocumentType docType,
        String fileName,
        String mimeType,
        long sizeBytes,
        String storageKey,
        long uploadedBy,
        OffsetDateTime uploadedAt,
        Long sourceProfileDocumentId) {

    /** Копия метаданных со ссылкой на профильный оригинал: для ответа после переноса. */
    public static Document copyOf(Document source, Long profileDocumentId) {
        return new Document(
                source.id,
                source.applicationId,
                source.docType,
                source.fileName,
                source.mimeType,
                source.sizeBytes,
                source.storageKey,
                source.uploadedBy,
                source.uploadedAt,
                profileDocumentId);
    }
}
