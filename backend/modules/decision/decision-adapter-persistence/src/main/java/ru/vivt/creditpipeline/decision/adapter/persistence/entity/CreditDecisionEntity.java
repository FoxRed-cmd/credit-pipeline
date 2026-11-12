package ru.vivt.creditpipeline.decision.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.decision.domain.model.DecisionMode;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;

/** Кредитное решение; {@code application_id} — ссылка на applications без FK. */
@Entity
@Table(schema = "decision", name = "credit_decisions")
public class CreditDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DecisionType decision;

    @Column(nullable = false, columnDefinition = "text")
    private String reason;

    @Column(name = "approved_amount", precision = 14, scale = 2)
    private BigDecimal approvedAmount;

    @Column(name = "approved_term_months")
    private Integer approvedTermMonths;

    @Column(name = "interest_rate", precision = 5, scale = 2)
    private BigDecimal interestRate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private DecisionMode mode;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected CreditDecisionEntity() {}

    public CreditDecisionEntity(
            Long applicationId,
            DecisionType decision,
            String reason,
            BigDecimal approvedAmount,
            Integer approvedTermMonths,
            BigDecimal interestRate,
            DecisionMode mode,
            Long decidedBy,
            OffsetDateTime createdAt) {
        this.applicationId = applicationId;
        this.decision = decision;
        this.reason = reason;
        this.approvedAmount = approvedAmount;
        this.approvedTermMonths = approvedTermMonths;
        this.interestRate = interestRate;
        this.mode = mode;
        this.decidedBy = decidedBy;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public DecisionType getDecision() {
        return decision;
    }

    public String getReason() {
        return reason;
    }

    public BigDecimal getApprovedAmount() {
        return approvedAmount;
    }

    public Integer getApprovedTermMonths() {
        return approvedTermMonths;
    }

    public BigDecimal getInterestRate() {
        return interestRate;
    }

    public DecisionMode getMode() {
        return mode;
    }

    public Long getDecidedBy() {
        return decidedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
