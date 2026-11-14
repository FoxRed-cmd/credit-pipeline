package ru.vivt.creditpipeline.decision.api.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Договор, сформированный из кредитного решения. Платёж и график вычисляются из суммы,
 * срока и ставки; {@code signedAt} заполняется при подписании клиентом.
 */
public record ContractSummary(
        Long id,
        long applicationId,
        String contractNumber,
        BigDecimal amount,
        Integer termMonths,
        BigDecimal interestRate,
        BigDecimal monthlyPayment,
        LocalDate firstPaymentDate,
        OffsetDateTime createdAt,
        OffsetDateTime signedAt) {}
