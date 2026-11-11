package ru.vivt.creditpipeline.applications.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Анкета заёмщика по конкретной заявке. */
public record BorrowerProfile(
        Long id,
        Long applicationId,
        BigDecimal monthlyIncome,
        IncomeConfirmation incomeConfirmation,
        EmploymentType employmentType,
        LocalDate employmentStartDate,
        BigDecimal existingMonthlyPayments,
        OffsetDateTime createdAt) {

    public BorrowerProfile withDetails(
            BigDecimal newMonthlyIncome,
            IncomeConfirmation newIncomeConfirmation,
            EmploymentType newEmploymentType,
            LocalDate newEmploymentStartDate,
            BigDecimal newExistingMonthlyPayments) {
        return new BorrowerProfile(
                id,
                applicationId,
                newMonthlyIncome,
                newIncomeConfirmation,
                newEmploymentType,
                newEmploymentStartDate,
                newExistingMonthlyPayments,
                createdAt);
    }
}
