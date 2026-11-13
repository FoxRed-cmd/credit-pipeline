package ru.vivt.creditpipeline.decision.api.model;

/**
 * Состояние заявки после применения кредитной политики. Повторный вызов активности
 * возвращает текущий статус и не создаёт второй переход.
 */
public enum DecisionResult {
    APPROVED,
    REJECTED,

    /** Решение автоматически не принято: заявка ждёт специалиста. */
    UNDER_REVIEW
}
