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
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;

/**
 * Задание outbox в {@code notifications.transactional_emails}. Переменные шаблона лежат
 * JSON-текстом: они нужны только до отправки, а после неё стираются.
 */
@Entity
@Table(schema = "notifications", name = "transactional_emails")
public class TransactionalEmailEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TransactionalEmailTemplate template;

    @Column(nullable = false, columnDefinition = "text")
    private String parameters;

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

    protected TransactionalEmailEntity() {}

    public TransactionalEmailEntity(
            Long id,
            String recipient,
            TransactionalEmailTemplate template,
            String parameters,
            DeliveryStatus status,
            int attempts,
            OffsetDateTime nextAttemptAt,
            String lastError,
            OffsetDateTime sentAt,
            OffsetDateTime createdAt) {
        this.id = id;
        this.recipient = recipient;
        this.template = template;
        this.parameters = parameters;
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

    /** Переменные шаблона стираются: токен из письма не должен жить в базе после отправки. */
    public void markSent(OffsetDateTime sentAt) {
        this.status = DeliveryStatus.SENT;
        this.sentAt = sentAt;
        this.lastError = null;
        this.parameters = "{}";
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

    public Long getId() {
        return id;
    }

    public String getRecipient() {
        return recipient;
    }

    public TransactionalEmailTemplate getTemplate() {
        return template;
    }

    public String getParameters() {
        return parameters;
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
