package ru.vivt.creditpipeline.documents.domain.model;

import java.time.OffsetDateTime;

/**
 * Документ личной библиотеки клиента. Хранится за пределами заявки, чтобы один и тот же
 * паспорт или справка о доходах переиспользовались при следующей заявке.
 */
public record ProfileDocument(
        Long id,
        long userId,
        DocumentType docType,
        String fileName,
        String mimeType,
        long sizeBytes,
        String storageKey,
        OffsetDateTime uploadedAt) {}
