package ru.vivt.creditpipeline.decision.api.model;

import java.math.BigDecimal;

/**
 * Ручное решение специалиста до проверки: исход, обоснование и утверждённые условия.
 * Ставку специалист не задаёт — её определяет балл по справочнику.
 */
public record ManualDecisionRequest(
        boolean approved, BigDecimal approvedAmount, Integer approvedTermMonths, String reason) {}
