package ru.vivt.creditpipeline.notifications.usecase.event;

import ru.vivt.creditpipeline.notifications.domain.model.Notification;

/**
 * Уведомление сохранено. Web-адаптер отправляет его в сокет после коммита транзакции:
 * интерфейс получает только те уведомления, которые действительно записаны.
 */
public record NotificationCreatedEvent(Notification notification) {}
