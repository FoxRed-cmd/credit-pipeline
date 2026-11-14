package ru.vivt.creditpipeline.decision.api.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Кредитное решение для карточки и ответа REST. {@code mode} — {@code AUTO} или
 * {@code MANUAL}; у системного решения {@code decidedBy} пуст.
 */
public record DecisionSummary(
        String decision,
        String reason,
        String mode,
        BigDecimal approvedAmount,
        Integer approvedTermMonths,
        BigDecimal interestRate,
        String decidedBy,
        OffsetDateTime createdAt) {}
