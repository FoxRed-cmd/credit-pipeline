package ru.vivt.creditpipeline.notifications.domain.model;

/** Причина уведомления клиенту. */
public enum NotificationType {
    STATUS_CHANGED,
    DOCUMENTS_REQUESTED,
    DECISION_MADE,
    CONTRACT_READY
}
