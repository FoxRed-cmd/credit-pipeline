package ru.vivt.creditpipeline.identity.domain.model;

import java.time.OffsetDateTime;

/**
 * Одна попытка подтверждения личности: отправка кода и её результат. Код в открытом
 * виде не хранится — только HMAC с солью и серверным секретом.
 */
public record IdentityVerification(
        Long id,
        long clientId,
        Long applicationId,
        IdentityChannel channel,
        String codeHash,
        String salt,
        IdentityVerificationStatus status,
        int attempts,
        OffsetDateTime sentAt,
        OffsetDateTime expiresAt,
        OffsetDateTime confirmedAt,
        OffsetDateTime validUntil,
        String ip) {

    public static IdentityVerification pending(
            long clientId,
            long applicationId,
            IdentityChannel channel,
            String codeHash,
            String salt,
            OffsetDateTime sentAt,
            OffsetDateTime expiresAt,
            String ip) {
        return new IdentityVerification(
                null,
                clientId,
                applicationId,
                channel,
                codeHash,
                salt,
                IdentityVerificationStatus.PENDING,
                0,
                sentAt,
                expiresAt,
                null,
                null,
                ip);
    }

    public boolean isPending() {
        return status == IdentityVerificationStatus.PENDING;
    }

    public boolean isCodeAlive(OffsetDateTime now) {
        return isPending() && expiresAt.isAfter(now);
    }

    public boolean hasAttemptsLeft() {
        return attempts < IdentityVerificationPolicy.MAX_ATTEMPTS;
    }

    public int attemptsLeft() {
        return Math.max(0, IdentityVerificationPolicy.MAX_ATTEMPTS - attempts);
    }

    public boolean isConfirmedAndValid(OffsetDateTime now) {
        return status == IdentityVerificationStatus.CONFIRMED && validUntil != null && validUntil.isAfter(now);
    }

    /** Успешный ввод кода: попытка закрывается, подтверждение живёт 15 минут. */
    public IdentityVerification confirm(OffsetDateTime now) {
        return new IdentityVerification(
                id,
                clientId,
                applicationId,
                channel,
                codeHash,
                salt,
                IdentityVerificationStatus.CONFIRMED,
                attempts + 1,
                sentAt,
                expiresAt,
                now,
                now.plus(IdentityVerificationPolicy.VALIDITY),
                ip);
    }

    /** Неверный код: попытка расходуется, после пятой строка становится {@code FAILED}. */
    public IdentityVerification recordFailedAttempt() {
        int nextAttempts = Math.min(IdentityVerificationPolicy.MAX_ATTEMPTS, attempts + 1);
        return new IdentityVerification(
                id,
                clientId,
                applicationId,
                channel,
                codeHash,
                salt,
                nextAttempts >= IdentityVerificationPolicy.MAX_ATTEMPTS
                        ? IdentityVerificationStatus.FAILED
                        : IdentityVerificationStatus.PENDING,
                nextAttempts,
                sentAt,
                expiresAt,
                confirmedAt,
                validUntil,
                ip);
    }

    public IdentityVerification expire() {
        return new IdentityVerification(
                id,
                clientId,
                applicationId,
                channel,
                codeHash,
                salt,
                IdentityVerificationStatus.EXPIRED,
                attempts,
                sentAt,
                expiresAt,
                confirmedAt,
                validUntil,
                ip);
    }
}
