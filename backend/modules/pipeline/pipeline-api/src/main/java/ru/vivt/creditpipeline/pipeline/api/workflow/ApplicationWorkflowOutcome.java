package ru.vivt.creditpipeline.pipeline.api.workflow;

/**
 * Терминальное состояние экземпляра воркфлоу. {@code ISSUED} — подпись клиента и
 * автоматическая выдача, {@code CANCELLED} — отказ клиента, {@code EXPIRED} — истёк срок
 * одобрения, {@code REJECTED} — отказ банка по кредитной политике.
 */
public enum ApplicationWorkflowOutcome {
    ISSUED,
    CANCELLED,
    EXPIRED,
    REJECTED
}
