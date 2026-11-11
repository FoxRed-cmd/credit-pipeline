package ru.vivt.creditpipeline.documents.api;

import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.api.model.DocumentType;

/** Метаданные сохранённого документа и свежая ссылка на скачивание. */
public record StoredDocument(
        long id,
        DocumentType docType,
        String fileName,
        String mimeType,
        long sizeBytes,
        OffsetDateTime uploadedAt,
        String downloadUrl,
        OffsetDateTime downloadUrlExpiresAt) {}
