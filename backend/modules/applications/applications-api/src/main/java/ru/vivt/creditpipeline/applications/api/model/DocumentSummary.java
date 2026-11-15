package ru.vivt.creditpipeline.applications.api.model;

import java.time.OffsetDateTime;

/**
 * Документ в карточке заявки: метаданные и короткоживущая ссылка на скачивание.
 * Модуль заявок не хранит документы, а получает этот срез от модуля документов.
 */
public record DocumentSummary(
        long id,
        String docType,
        String fileName,
        String mimeType,
        long sizeBytes,
        OffsetDateTime uploadedAt,
        String downloadUrl,
        OffsetDateTime downloadUrlExpiresAt,
        Long sourceProfileDocumentId) {}
