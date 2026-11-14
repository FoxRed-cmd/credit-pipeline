package ru.vivt.creditpipeline.notifications.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryChannel;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;

/**
 * Задание outbox в {@code notifications.notification_deliveries}. Ссылка на уведомление —
 * идентификатор без JPA-ассоциации: строку читает и меняет шедуллер, а не граф сущностей.
 */
@Entity
@Table(schema = "notifications", name = "notification_deliveries")
public class NotificationDeliveryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notification_id", nullable = false)
    private Long notificationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeliveryChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeliveryStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private OffsetDateTime nextAttemptAt;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected NotificationDeliveryEntity() {}

    public NotificationDeliveryEntity(
            Long id,
            Long notificationId,
            DeliveryChannel channel,
            DeliveryStatus status,
            int attempts,
            OffsetDateTime nextAttemptAt,
            String lastError,
            OffsetDateTime sentAt,
            OffsetDateTime createdAt) {
        this.id = id;
        this.notificationId = notificationId;
        this.channel = channel;
        this.status = status;
        this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt;
        this.lastError = lastError;
        this.sentAt = sentAt;
        this.createdAt = createdAt;
    }

    public void markSending() {
        this.status = DeliveryStatus.SENDING;
    }

    public void markSent(OffsetDateTime sentAt) {
        this.status = DeliveryStatus.SENT;
        this.sentAt = sentAt;
        this.lastError = null;
    }

    public void markFailed(int attempts, OffsetDateTime nextAttemptAt, String lastError) {
        this.status = DeliveryStatus.FAILED;
        this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt;
        this.lastError = lastError;
    }

    public void markDead(int attempts, String lastError) {
        this.status = DeliveryStatus.DEAD;
        this.attempts = attempts;
        this.lastError = lastError;
    }

    public void resetToPending(OffsetDateTime now) {
        this.status = DeliveryStatus.PENDING;
        this.attempts = 0;
        this.nextAttemptAt = now;
        this.lastError = null;
        this.sentAt = null;
    }

    public Long getId() {
        return id;
    }

    public Long getNotificationId() {
        return notificationId;
    }

    public DeliveryChannel getChannel() {
        return channel;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public OffsetDateTime getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public OffsetDateTime getSentAt() {
        return sentAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
