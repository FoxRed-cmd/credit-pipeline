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
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;

/**
 * Уведомление в схеме {@code notifications}. Связи с {@code accounts.users} и
 * {@code applications.credit_applications} хранятся идентификаторами: это чужие схемы,
 * и модуль не тянет их JPA-ассоциациями. Тип — доменный enum, без сгенерированного
 * контракта.
 */
@Entity
@Table(schema = "notifications", name = "notifications")
public class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "application_id")
    private Long applicationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private NotificationType type;

    @Column(nullable = false, length = 255)
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "read_at")
    private OffsetDateTime readAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected NotificationEntity() {}

    public NotificationEntity(
            Long id,
            Long userId,
            Long applicationId,
            NotificationType type,
            String subject,
            String body,
            OffsetDateTime readAt,
            OffsetDateTime createdAt) {
        this.id = id;
        this.userId = userId;
        this.applicationId = applicationId;
        this.type = type;
        this.subject = subject;
        this.body = body;
        this.readAt = readAt;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public OffsetDateTime getReadAt() {
        return readAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
