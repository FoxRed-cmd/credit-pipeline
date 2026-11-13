package ru.vivt.creditpipeline.pipeline.api.workflow;

/**
 * Чем закончился автоматический участок конвейера: финальным решением по заявке.
 * Ожидание подписи, таймер истечения и выдача добавляются тикетом 07.
 */
public enum ApplicationWorkflowOutcome {
    APPROVED,
    REJECTED
}
