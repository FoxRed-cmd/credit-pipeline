package ru.vivt.creditpipeline.decision.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Кредитное решение. У системного решения {@code mode = AUTO} и {@code decidedBy = null};
 * условия одобрения заполнены только при {@link DecisionType#APPROVED}.
 */
public record CreditDecision(
        Long id,
        long applicationId,
        DecisionType decision,
        String reason,
        BigDecimal approvedAmount,
        Integer approvedTermMonths,
        BigDecimal interestRate,
        DecisionMode mode,
        Long decidedBy,
        OffsetDateTime createdAt) {}
