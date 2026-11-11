package ru.vivt.creditpipeline.applications.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.domain.model.EmploymentType;
import ru.vivt.creditpipeline.applications.domain.model.IncomeConfirmation;

/** Анкета заёмщика по конкретной заявке: связь с заявкой остаётся внутри схемы applications. */
@Entity
@Table(schema = "applications", name = "borrower_profiles")
public class BorrowerProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false, unique = true)
    private CreditApplicationEntity application;

    @Column(name = "monthly_income", nullable = false, precision = 12, scale = 2)
    private BigDecimal monthlyIncome;

    @Enumerated(EnumType.STRING)
    @Column(name = "income_confirmation", nullable = false, length = 16)
    private IncomeConfirmation incomeConfirmation;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 24)
    private EmploymentType employmentType;

    @Column(name = "employment_start_date")
    private LocalDate employmentStartDate;

    @Column(name = "existing_monthly_payments", nullable = false, precision = 12, scale = 2)
    private BigDecimal existingMonthlyPayments;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected BorrowerProfileEntity() {}

    public BorrowerProfileEntity(
            CreditApplicationEntity application,
            BigDecimal monthlyIncome,
            IncomeConfirmation incomeConfirmation,
            EmploymentType employmentType,
            LocalDate employmentStartDate,
            BigDecimal existingMonthlyPayments,
            OffsetDateTime createdAt) {
        this.application = application;
        this.createdAt = createdAt;
        update(monthlyIncome, incomeConfirmation, employmentType, employmentStartDate, existingMonthlyPayments);
    }

    public void update(
            BigDecimal monthlyIncome,
            IncomeConfirmation incomeConfirmation,
            EmploymentType employmentType,
            LocalDate employmentStartDate,
            BigDecimal existingMonthlyPayments) {
        this.monthlyIncome = monthlyIncome;
        this.incomeConfirmation = incomeConfirmation;
        this.employmentType = employmentType;
        this.employmentStartDate = employmentStartDate;
        this.existingMonthlyPayments = existingMonthlyPayments;
    }

    public Long getId() {
        return id;
    }

    public CreditApplicationEntity getApplication() {
        return application;
    }

    public BigDecimal getMonthlyIncome() {
        return monthlyIncome;
    }

    public IncomeConfirmation getIncomeConfirmation() {
        return incomeConfirmation;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public LocalDate getEmploymentStartDate() {
        return employmentStartDate;
    }

    public BigDecimal getExistingMonthlyPayments() {
        return existingMonthlyPayments;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
