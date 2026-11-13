package ru.vivt.creditpipeline.applications.api.event;

/**
 * Клиент подписал договор: заявка переходит в {@code CONTRACT_SIGNED}. Событие ставит в
 * outbox сигнал {@code sign} (тикеты 07 и 22).
 */
public record ApplicationSignedEvent(long applicationId) {}
