package ru.vivt.creditpipeline.decision.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Кредитный договор; {@code application_id} — ссылка на applications без FK. */
@Entity
@Table(schema = "decision", name = "credit_contracts")
public class CreditContractEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false, unique = true)
    private Long applicationId;

    @Column(name = "decision_id", nullable = false, unique = true)
    private Long decisionId;

    @Column(name = "contract_number", nullable = false, length = 32, unique = true)
    private String contractNumber;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "monthly_payment", nullable = false, precision = 12, scale = 2)
    private BigDecimal monthlyPayment;

    @Column(name = "term_months", nullable = false)
    private Integer termMonths;

    @Column(name = "interest_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRate;

    @Column(name = "first_payment_date", nullable = false)
    private LocalDate firstPaymentDate;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "signed_at")
    private OffsetDateTime signedAt;

    protected CreditContractEntity() {}

    public CreditContractEntity(
            Long applicationId,
            Long decisionId,
            String contractNumber,
            BigDecimal amount,
            BigDecimal monthlyPayment,
            Integer termMonths,
            BigDecimal interestRate,
            LocalDate firstPaymentDate,
            OffsetDateTime createdAt,
            OffsetDateTime signedAt) {
        this.applicationId = applicationId;
        this.decisionId = decisionId;
        this.contractNumber = contractNumber;
        this.amount = amount;
        this.monthlyPayment = monthlyPayment;
        this.termMonths = termMonths;
        this.interestRate = interestRate;
        this.firstPaymentDate = firstPaymentDate;
        this.createdAt = createdAt;
        this.signedAt = signedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public Long getDecisionId() {
        return decisionId;
    }

    public String getContractNumber() {
        return contractNumber;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getMonthlyPayment() {
        return monthlyPayment;
    }

    public Integer getTermMonths() {
        return termMonths;
    }

    public BigDecimal getInterestRate() {
        return interestRate;
    }

    public LocalDate getFirstPaymentDate() {
        return firstPaymentDate;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getSignedAt() {
        return signedAt;
    }

    public void sign(OffsetDateTime signed) {
        this.signedAt = signed;
    }
}
