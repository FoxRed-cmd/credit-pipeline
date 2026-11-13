package ru.vivt.creditpipeline.applications.api.event;

/**
 * Клиент отказался от предложения: заявка переходит в {@code CANCELLED}. Событие ставит в
 * outbox сигнал {@code decline} (тикеты 07 и 22).
 */
public record ApplicationDeclinedEvent(long applicationId) {}
