package ru.vivt.creditpipeline.decision.api.port;

import java.math.BigDecimal;

/** Агрегаты кредитных решений для отчётов соседних модулей. Реализуется модулем решений. */
public interface DecisionStatistics {

    /** Суммарная одобренная сумма по всем решениям {@code APPROVED}. */
    BigDecimal approvedAmountSum();
}
