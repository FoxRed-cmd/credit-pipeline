package ru.vivt.creditpipeline.notifications.usecase.result;

import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;

/**
 * Строка админского экрана доставок: состояние outbox плюс данные уведомления, которые
 * администратору нужны, чтобы понять, кому и какое письмо не ушло.
 */
public record DeliveryView(NotificationDelivery delivery, NotificationType notificationType, String recipientEmail) {}
