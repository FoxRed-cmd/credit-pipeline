package ru.vivt.creditpipeline.documents.domain.model;

import java.time.OffsetDateTime;

/**
 * Документ личной библиотеки клиента. Хранится за пределами заявки, чтобы один и тот же
 * паспорт или справка о доходах переиспользовались при следующей заявке.
 *
 * <p>{@code contentSha256} — хеш содержимого (ADR 0024): по нему видно, заменил ли клиент файл
 * или повторно загрузил тот же. У строк, загруженных до появления хеша, значение {@code null}.
 */
public record ProfileDocument(
        Long id,
        long userId,
        DocumentType docType,
        String fileName,
        String mimeType,
        long sizeBytes,
        String contentSha256,
        String storageKey,
        OffsetDateTime uploadedAt) {}
