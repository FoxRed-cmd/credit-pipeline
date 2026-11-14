package ru.vivt.creditpipeline.applications.api.model;

import java.math.BigDecimal;

/**
 * Ручное решение специалиста по исключению. Применяется к заявке после того, как модуль
 * решений сохранил само кредитное решение: заявка проверяет переход, пишет историю и
 * выставляет срок действия одобрения.
 */
public record ManualDecision(
        boolean approved,
        BigDecimal approvedAmount,
        Integer approvedTermMonths,
        String reason,
        long decidedByUserId,
        String decidedByEmail) {}
