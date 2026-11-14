package ru.vivt.creditpipeline.notifications.domain.model;

import java.time.OffsetDateTime;

/**
 * Уведомление в личном списке пользователя. Ссылки на пользователя и заявку — только
 * идентификаторы: это чужие модули, и уведомление не тянет их модели.
 */
public record Notification(
        Long id,
        long userId,
        Long applicationId,
        NotificationType type,
        String subject,
        String body,
        OffsetDateTime readAt,
        OffsetDateTime createdAt) {

    /** Новое непрочитанное уведомление: идентификатор присвоит хранилище. */
    public static Notification unread(
            long userId,
            Long applicationId,
            NotificationType type,
            String subject,
            String body,
            OffsetDateTime createdAt) {
        return new Notification(null, userId, applicationId, type, subject, body, null, createdAt);
    }

    public boolean isUnread() {
        return readAt == null;
    }

    /** Отметка прочтения идемпотентна: повторный вызов не сдвигает время. */
    public Notification markRead(OffsetDateTime at) {
        return isUnread() ? new Notification(id, userId, applicationId, type, subject, body, at, createdAt) : this;
    }
}
