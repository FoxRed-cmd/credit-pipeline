package ru.vivt.creditpipeline.accounts.usecase.result;

import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;

/** Ожидающая смена почты для {@code GET /me} и ответа на запрос смены. */
public record PendingEmailChangeView(String newEmail, OffsetDateTime requestedAt, OffsetDateTime expiresAt) {

    public static PendingEmailChangeView of(PendingEmailChange change) {
        return new PendingEmailChangeView(change.newEmail(), change.createdAt(), change.expiresAt());
    }
}
