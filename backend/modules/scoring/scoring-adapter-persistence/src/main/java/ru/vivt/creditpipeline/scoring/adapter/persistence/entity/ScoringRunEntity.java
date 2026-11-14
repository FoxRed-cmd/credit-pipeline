package ru.vivt.creditpipeline.scoring.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Один расчёт скоринга; {@code application_id} — ссылка на схему applications без FK. */
@Entity
@Table(schema = "scoring", name = "scoring_runs")
public class ScoringRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(nullable = false)
    private Integer score;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal pdn;

    @Column(name = "monthly_payment", nullable = false, precision = 12, scale = 2)
    private BigDecimal monthlyPayment;

    @Column(name = "factor_credit_history", nullable = false, precision = 4, scale = 3)
    private BigDecimal factorCreditHistory;

    @Column(name = "factor_income", nullable = false, precision = 4, scale = 3)
    private BigDecimal factorIncome;

    @Column(name = "factor_employment", nullable = false, precision = 4, scale = 3)
    private BigDecimal factorEmployment;

    @Column(name = "factor_other", nullable = false, precision = 4, scale = 3)
    private BigDecimal factorOther;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bureau_summary", columnDefinition = "jsonb")
    private Map<String, Object> bureauSummary;

    @Column(name = "recommendation", length = 16)
    private String recommendation;

    @Column(name = "recommendation_reason", columnDefinition = "text")
    private String recommendationReason;

    @Column(name = "model_version", nullable = false, length = 16)
    private String modelVersion;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected ScoringRunEntity() {}

    public ScoringRunEntity(
            Long applicationId,
            Integer score,
            BigDecimal pdn,
            BigDecimal monthlyPayment,
            BigDecimal factorCreditHistory,
            BigDecimal factorIncome,
            BigDecimal factorEmployment,
            BigDecimal factorOther,
            Map<String, Object> bureauSummary,
            String modelVersion,
            Long createdBy,
            OffsetDateTime createdAt) {
        this.applicationId = applicationId;
        this.score = score;
        this.pdn = pdn;
        this.monthlyPayment = monthlyPayment;
        this.factorCreditHistory = factorCreditHistory;
        this.factorIncome = factorIncome;
        this.factorEmployment = factorEmployment;
        this.factorOther = factorOther;
        this.bureauSummary = bureauSummary;
        this.modelVersion = modelVersion;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public Integer getScore() {
        return score;
    }

    public BigDecimal getPdn() {
        return pdn;
    }

    public BigDecimal getMonthlyPayment() {
        return monthlyPayment;
    }

    public BigDecimal getFactorCreditHistory() {
        return factorCreditHistory;
    }

    public BigDecimal getFactorIncome() {
        return factorIncome;
    }

    public BigDecimal getFactorEmployment() {
        return factorEmployment;
    }

    public BigDecimal getFactorOther() {
        return factorOther;
    }

    public Map<String, Object> getBureauSummary() {
        return bureauSummary;
    }

    public String getRecommendation() {
        return recommendation;
    }

    public String getRecommendationReason() {
        return recommendationReason;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    /** Рекомендацию выносит модуль решений после расчёта, поэтому она пишется отдельно. */
    public void recordRecommendation(String recommendation, String reason) {
        this.recommendation = recommendation;
        this.recommendationReason = reason;
    }
}
