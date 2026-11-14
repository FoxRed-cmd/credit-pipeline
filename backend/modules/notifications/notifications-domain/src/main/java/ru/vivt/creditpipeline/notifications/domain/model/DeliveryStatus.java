package ru.vivt.creditpipeline.notifications.domain.model;

/**
 * Состояние задания outbox: ждёт отправки, отправляется, доставлено, ошибка с повтором
 * или исчерпанные попытки.
 */
public enum DeliveryStatus {
    PENDING,
    SENDING,
    SENT,
    FAILED,
    DEAD
}
