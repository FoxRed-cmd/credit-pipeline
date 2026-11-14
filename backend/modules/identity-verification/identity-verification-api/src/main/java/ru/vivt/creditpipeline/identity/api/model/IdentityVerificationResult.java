package ru.vivt.creditpipeline.identity.api.model;

import java.time.OffsetDateTime;

/** Ответ {@code confirm}: действующее подтверждение личности. */
public record IdentityVerificationResult(
        OffsetDateTime verifiedAt, OffsetDateTime validUntil, String channel, String phoneMasked) {}
