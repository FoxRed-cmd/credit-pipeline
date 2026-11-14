package ru.vivt.creditpipeline.identity.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.identity.domain.model.IdentityChannel;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerification;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerificationStatus;

/**
 * Одна попытка подтверждения личности. {@code client_id} и {@code application_id}
 * ссылаются на чужие схемы только по значению, без FK.
 */
@Entity
@Table(schema = "identity_verification", name = "identity_verifications")
public class IdentityVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "application_id")
    private Long applicationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private IdentityChannel channel;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(nullable = false, length = 32)
    private String salt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private IdentityVerificationStatus status;

    @Column(nullable = false)
    private Integer attempts;

    @Column(name = "sent_at", nullable = false)
    private OffsetDateTime sentAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "confirmed_at")
    private OffsetDateTime confirmedAt;

    @Column(name = "valid_until")
    private OffsetDateTime validUntil;

    @Column(length = 45)
    private String ip;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected IdentityVerificationEntity() {}

    public IdentityVerificationEntity(IdentityVerification verification) {
        this.clientId = verification.clientId();
        this.applicationId = verification.applicationId();
        this.channel = verification.channel();
        this.codeHash = verification.codeHash();
        this.salt = verification.salt();
        this.status = verification.status();
        this.attempts = verification.attempts();
        this.sentAt = verification.sentAt();
        this.expiresAt = verification.expiresAt();
        this.confirmedAt = verification.confirmedAt();
        this.validUntil = verification.validUntil();
        this.ip = verification.ip();
        this.createdAt = verification.sentAt();
    }

    public Long getId() {
        return id;
    }

    public Long getClientId() {
        return clientId;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public IdentityChannel getChannel() {
        return channel;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public String getSalt() {
        return salt;
    }

    public IdentityVerificationStatus getStatus() {
        return status;
    }

    public Integer getAttempts() {
        return attempts;
    }

    public OffsetDateTime getSentAt() {
        return sentAt;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public OffsetDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public OffsetDateTime getValidUntil() {
        return validUntil;
    }

    public String getIp() {
        return ip;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    /** Состояние меняется только доменными методами попытки. */
    public void apply(IdentityVerification verification) {
        this.status = verification.status();
        this.attempts = verification.attempts();
        this.confirmedAt = verification.confirmedAt();
        this.validUntil = verification.validUntil();
    }
}
