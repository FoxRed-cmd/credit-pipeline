package ru.vivt.creditpipeline.documents.internal.storage;

import java.time.OffsetDateTime;

/** Presigned GET-ссылка на объект и момент, когда она перестанет работать. */
public record PresignedUrl(String url, OffsetDateTime expiresAt) {}
