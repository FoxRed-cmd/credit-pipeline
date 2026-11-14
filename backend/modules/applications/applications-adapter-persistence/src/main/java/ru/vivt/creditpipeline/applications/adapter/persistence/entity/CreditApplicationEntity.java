package ru.vivt.creditpipeline.applications.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DecisionMode;

/** Заявка и её текущее состояние; {@code client_id} — ссылка на схему clients без FK. */
@Entity
@Table(schema = "applications", name = "credit_applications")
public class CreditApplicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String number;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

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

    @Column(name = "current_pdn", precision = 5, scale = 2)
    private BigDecimal currentPdn;

    @Column(name = "current_rate", precision = 5, scale = 2)
    private BigDecimal currentRate;

    @Column(name = "monthly_payment", precision = 12, scale = 2)
    private BigDecimal monthlyPayment;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_mode", length = 8)
    private DecisionMode decisionMode;

    /**
     * Оптимистичная блокировка переходов: гонку таймера и подписи/отказа разрешает
     * версия строки. Инфраструктурная деталь, в доменный {@code CreditApplication} не входит.
     */
    @Version
    @Column(nullable = false)
    private Long version;

    protected CreditApplicationEntity() {}

    public CreditApplicationEntity(
            String number,
            Long clientId,
            BigDecimal amount,
            Integer termMonths,
            String purpose,
            ApplicationStatus status,
            OffsetDateTime createdAt) {
        this.number = number;
        this.clientId = clientId;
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

    public Long getClientId() {
        return clientId;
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

    public BigDecimal getCurrentPdn() {
        return currentPdn;
    }

    public BigDecimal getCurrentRate() {
        return currentRate;
    }

    public BigDecimal getMonthlyPayment() {
        return monthlyPayment;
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

    public DecisionMode getDecisionMode() {
        return decisionMode;
    }

    /** Условия меняются только в черновике; сервис проверяет статус до вызова. */
    public void updateTerms(BigDecimal amount, Integer termMonths, String purpose, OffsetDateTime now) {
        this.amount = amount;
        this.termMonths = termMonths;
        this.purpose = purpose;
        this.updatedAt = now;
    }

    /** Снимок последнего расчёта скоринга для реестра и карточки. */
    public void updateScoring(Integer score, BigDecimal pdn, BigDecimal rate, BigDecimal payment, OffsetDateTime now) {
        this.currentScore = score;
        this.currentPdn = pdn;
        this.currentRate = rate;
        this.monthlyPayment = payment;
        this.updatedAt = now;
    }

    /** Новый статус выставляет только сервисный слой после проверки таблицы переходов. */
    public void changeStatus(ApplicationStatus target, OffsetDateTime approvalExpiresAt, OffsetDateTime now) {
        this.status = target;
        this.approvalExpiresAt = approvalExpiresAt;
        this.updatedAt = now;
        if (target == ApplicationStatus.SUBMITTED) {
            this.submittedAt = now;
        }
        if (target == ApplicationStatus.APPROVED || target == ApplicationStatus.REJECTED) {
            this.decidedAt = now;
        }
    }

    /** Снимок способа принятия решения для фильтра реестра. */
    public void changeDecisionMode(DecisionMode mode, OffsetDateTime now) {
        this.decisionMode = mode;
        this.updatedAt = now;
    }
}
