package ru.vivt.creditpipeline.accounts.usecase.port.out;

import java.time.OffsetDateTime;
import java.util.Optional;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;

/**
 * Хранилище ожидающих смен почты. Активное ожидание ({@code used_at IS NULL}) у пользователя
 * одно: новая запись заменяет прежнюю, а подтверждённые строки остаются для разбора
 * повторных переходов по ссылке.
 */
public interface PendingEmailChangeRepository {

    PendingEmailChange save(PendingEmailChange change);

    Optional<PendingEmailChange> findByTokenHash(String tokenHash);

    /** Активное (ещё не подтверждённое) ожидание пользователя, даже если срок уже истёк. */
    Optional<PendingEmailChange> findActiveByUserId(long userId);

    /**
     * Помечает активное ожидание использованным: новое письмо заменяет предыдущее, и старая
     * ссылка отвечает «уже использована», а не «не найдена» (ADR 0023). Отметка сбрасывается на
     * диск до вставки новой строки, иначе частичный уникальный индекс не пропустит её.
     */
    void markActiveUsedByUserId(long userId, OffsetDateTime usedAt);

    /** Удаляет активное ожидание: отмена пользователем убирает ссылку целиком. */
    void deleteActiveByUserId(long userId);

    /** Когда пользователь последний раз подтверждал смену почты; {@code null} — не подтверждал. */
    OffsetDateTime findLatestUsedAt(long userId);

    void markUsed(long id, OffsetDateTime usedAt);
}
