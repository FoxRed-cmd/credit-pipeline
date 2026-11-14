package ru.vivt.creditpipeline.identity.domain.model;

/** Состояние одной попытки подтверждения личности (CHECK в {@code identity_verifications}). */
public enum IdentityVerificationStatus {
    PENDING,
    CONFIRMED,
    EXPIRED,
    FAILED
}
