package ru.vivt.creditpipeline.identity.api.model;

import java.time.OffsetDateTime;

/** Последнее подтверждение личности по заявке; {@code channel} — значение {@code SMS}. */
public record IdentityVerificationSummary(
        OffsetDateTime verifiedAt, OffsetDateTime validUntil, String channel, String phoneMasked) {}
