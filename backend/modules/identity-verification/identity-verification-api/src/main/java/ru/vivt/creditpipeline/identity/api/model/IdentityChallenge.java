package ru.vivt.creditpipeline.identity.api.model;

import java.time.OffsetDateTime;

/** Ответ {@code start}: маска телефона, сроки и (в демо) код в открытом виде. */
public record IdentityChallenge(
        long challengeId,
        String phoneMasked,
        OffsetDateTime expiresAt,
        OffsetDateTime resendAvailableAt,
        int attemptsLeft,
        String debugCode) {}
