package ru.vivt.creditpipeline.decision.api.event;

/**
 * Специалист применил ручное решение к заявке из очереди исключений. Событие ставит в
 * outbox сигнал {@code officerDecision}: воркфлоу просыпается, а состояние читает из
 * PostgreSQL (тикеты 10 и 22).
 */
public record OfficerDecisionAppliedEvent(long applicationId) {}
