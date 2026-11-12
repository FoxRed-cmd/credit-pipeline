package ru.vivt.creditpipeline.decision.domain.model;

import java.math.BigDecimal;

/** Входные данные правил решения: скоринг, клиент и условия заявки. */
public record DecisionInput(
        int score,
        BigDecimal pdn,
        boolean currentDelinquency,
        int ageAtMaturity,
        boolean knownClient,
        boolean documentsCurrent,
        BigDecimal amount,
        int termMonths) {}
