package ru.vivt.creditpipeline.core.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;

/** Заявка и её текущее состояние. */
@Entity
@Table(name = "credit_applications")
public class CreditApplicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String number;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private ClientEntity client;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "term_months", nullable = false)
    private Integer termMonths;

    @Column(nullable = false, length = 255)
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ApplicationStatus status;

    @Column(name = "current_score")
    private Integer currentScore;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "approval_expires_at")
    private OffsetDateTime approvalExpiresAt;

    protected CreditApplicationEntity() {}

    public CreditApplicationEntity(
            String number,
            ClientEntity client,
            BigDecimal amount,
            Integer termMonths,
            String purpose,
            ApplicationStatus status,
            OffsetDateTime createdAt) {
        this.number = number;
        this.client = client;
        this.amount = amount;
        this.termMonths = termMonths;
        this.purpose = purpose;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getNumber() {
        return number;
    }

    public ClientEntity getClient() {
        return client;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Integer getTermMonths() {
        return termMonths;
    }

    public String getPurpose() {
        return purpose;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public Integer getCurrentScore() {
        return currentScore;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public OffsetDateTime getSubmittedAt() {
        return submittedAt;
    }

    public OffsetDateTime getDecidedAt() {
        return decidedAt;
    }

    public OffsetDateTime getApprovalExpiresAt() {
        return approvalExpiresAt;
    }

    /** Условия меняются только в черновике; сервис проверяет статус до вызова. */
    public void updateTerms(BigDecimal amount, Integer termMonths, String purpose, OffsetDateTime now) {
        this.amount = amount;
        this.termMonths = termMonths;
        this.purpose = purpose;
        this.updatedAt = now;
    }

    /** Новый статус выставляет только сервисный слой после проверки таблицы переходов. */
    public void changeStatus(ApplicationStatus target, OffsetDateTime now) {
        this.status = target;
        this.updatedAt = now;
        if (target == ApplicationStatus.SUBMITTED) {
            this.submittedAt = now;
        }
        if (target == ApplicationStatus.APPROVED || target == ApplicationStatus.REJECTED) {
            this.decidedAt = now;
        }
    }
}
