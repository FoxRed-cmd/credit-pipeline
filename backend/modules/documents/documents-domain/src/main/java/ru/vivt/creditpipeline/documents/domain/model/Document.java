package ru.vivt.creditpipeline.documents.domain.model;

import java.time.OffsetDateTime;

/**
 * Метаданные файла, приложенного к заявке. Ссылки на заявку и пользователя хранятся
 * идентификаторами: это чужие модули, и документ не тянет их модели.
 */
public record Document(
        long id,
        long applicationId,
        DocumentType docType,
        String fileName,
        String mimeType,
        long sizeBytes,
        String storageKey,
        long uploadedBy,
        OffsetDateTime uploadedAt) {}
