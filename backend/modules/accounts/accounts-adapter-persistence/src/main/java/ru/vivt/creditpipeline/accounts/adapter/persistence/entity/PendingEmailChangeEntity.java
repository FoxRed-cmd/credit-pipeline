package ru.vivt.creditpipeline.accounts.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/**
 * Ожидающая подтверждения смена почты в {@code accounts.pending_email_changes}. Токен из
 * письма не хранится: в колонке {@code token_hash} лежит HMAC-SHA256 с серверным секретом.
 * Активное ожидание ({@code used_at IS NULL}) у пользователя одно — это держит частичный
 * уникальный индекс.
 */
@Entity
@Table(schema = "accounts", name = "pending_email_changes")
public class PendingEmailChangeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "new_email", nullable = false)
    private String newEmail;

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "used_at")
    private OffsetDateTime usedAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected PendingEmailChangeEntity() {}

    public PendingEmailChangeEntity(
            Long id,
            Long userId,
            String newEmail,
            String tokenHash,
            OffsetDateTime expiresAt,
            OffsetDateTime usedAt,
            OffsetDateTime createdAt) {
        this.id = id;
        this.userId = userId;
        this.newEmail = newEmail;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
        this.createdAt = createdAt;
    }

    public void markUsed(OffsetDateTime usedAt) {
        this.usedAt = usedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getNewEmail() {
        return newEmail;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public OffsetDateTime getUsedAt() {
        return usedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
