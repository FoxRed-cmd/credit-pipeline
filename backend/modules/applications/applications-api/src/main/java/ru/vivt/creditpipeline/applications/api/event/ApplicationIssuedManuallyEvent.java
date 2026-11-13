package ru.vivt.creditpipeline.applications.api.event;

/**
 * Специалист или администратор выдал кредит вручную: заявка переходит в {@code ISSUED}.
 * Событие ставит в outbox сигнал {@code issueManually} (тикеты 07 и 22).
 */
public record ApplicationIssuedManuallyEvent(long applicationId) {}
