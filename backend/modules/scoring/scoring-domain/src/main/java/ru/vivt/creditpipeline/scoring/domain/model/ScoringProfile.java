package ru.vivt.creditpipeline.scoring.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Вход скоринга: условия заявки, анкета заёмщика и дата рождения клиента. */
public record ScoringProfile(
        BigDecimal amount,
        int termMonths,
        BigDecimal monthlyIncome,
        IncomeConfirmation incomeConfirmation,
        EmploymentType employmentType,
        LocalDate employmentStartDate,
        BigDecimal existingMonthlyPayments,
        LocalDate birthDate) {}
