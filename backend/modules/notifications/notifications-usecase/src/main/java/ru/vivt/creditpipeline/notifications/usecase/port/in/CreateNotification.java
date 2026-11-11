package ru.vivt.creditpipeline.notifications.usecase.port.in;

import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;

/** Входной порт сценария «создать уведомление». */
public interface CreateNotification {

    Notification create(CreateNotificationCommand command);
}
