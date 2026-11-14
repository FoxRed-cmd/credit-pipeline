package ru.vivt.creditpipeline.applications.usecase.result;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Условия подписанного договора для ответа {@code sign}. */
public record ContractView(
        String contractNumber,
        BigDecimal amount,
        Integer termMonths,
        BigDecimal interestRate,
        BigDecimal monthlyPayment,
        LocalDate firstPaymentDate,
        OffsetDateTime createdAt,
        OffsetDateTime signedAt) {}
