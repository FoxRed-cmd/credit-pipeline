package ru.vivt.creditpipeline.applications.api.model;

/**
 * Состояние одобрения после сигнала подписи, отказа или таймера. Воркфлоу по нему решает,
 * завершать ли экземпляр; источник истины — статус заявки в PostgreSQL.
 */
public enum ApprovalState {
    /** Одобрение ещё действует: клиент не подписал и не отказался. */
    AWAITING_DECISION,
    ISSUED,
    CANCELLED,
    EXPIRED
}
