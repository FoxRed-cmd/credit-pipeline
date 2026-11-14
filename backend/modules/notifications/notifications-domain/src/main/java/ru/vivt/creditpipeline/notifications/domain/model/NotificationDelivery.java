package ru.vivt.creditpipeline.notifications.domain.model;

import java.time.OffsetDateTime;

/**
 * Задание транзакционного outbox: доставка одного уведомления во внешний канал (ADR 0011).
 * Хранится отдельно от уведомления, чтобы недоступность почты не откатывала бизнес-операцию.
 */
public record NotificationDelivery(
        Long id,
        long notificationId,
        DeliveryChannel channel,
        DeliveryStatus status,
        int attempts,
        OffsetDateTime nextAttemptAt,
        String lastError,
        OffsetDateTime sentAt,
        OffsetDateTime createdAt) {

    /** Новое задание: первая попытка назначена на момент создания. */
    public static NotificationDelivery pending(long notificationId, DeliveryChannel channel, OffsetDateTime createdAt) {
        return new NotificationDelivery(
                null, notificationId, channel, DeliveryStatus.PENDING, 0, createdAt, null, null, createdAt);
    }

    /** Ручной повтор имеет смысл для неотправленных и неудавшихся заданий. */
    public boolean isRetryable() {
        return status == DeliveryStatus.PENDING || status == DeliveryStatus.FAILED || status == DeliveryStatus.DEAD;
    }
}
