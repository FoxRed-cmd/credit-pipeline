package ru.vivt.creditpipeline.applications.api.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Анкета заёмщика в том виде, в котором её читает скоринг. Перечисления передаются
 * строками: {@code applications-api} не зависит от домена заявок.
 */
public record BorrowerProfileView(
        BigDecimal monthlyIncome,
        String incomeConfirmation,
        String employmentType,
        LocalDate employmentStartDate,
        BigDecimal existingMonthlyPayments) {}
