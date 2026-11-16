package ru.vivt.creditpipeline.accounts.domain.model;

import java.time.OffsetDateTime;

/**
 * Ожидающая подтверждения смена почты (ADR 0023). Новый адрес вступает в силу только после
 * перехода по ссылке из письма; до этого действует прежний. Активное ожидание у пользователя
 * одно: новое письмо заменяет предыдущее. В базе лежит только хеш токена.
 */
public record PendingEmailChange(
        Long id,
        long userId,
        String newEmail,
        String tokenHash,
        OffsetDateTime expiresAt,
        OffsetDateTime usedAt,
        OffsetDateTime createdAt) {

    /** Новое ожидание на 24 часа: идентификатор присвоит хранилище. */
    public static PendingEmailChange pending(long userId, String newEmail, String tokenHash, OffsetDateTime createdAt) {
        return new PendingEmailChange(
                null, userId, newEmail, tokenHash, createdAt.plus(EmailChangePolicy.TOKEN_TTL), null, createdAt);
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isExpired(OffsetDateTime now) {
        return !expiresAt.isAfter(now);
    }

    /** Отметка использования одноразовая: подтверждённая ссылка больше не действует. */
    public PendingEmailChange markUsed(OffsetDateTime at) {
        return isUsed() ? this : new PendingEmailChange(id, userId, newEmail, tokenHash, expiresAt, at, createdAt);
    }
}
