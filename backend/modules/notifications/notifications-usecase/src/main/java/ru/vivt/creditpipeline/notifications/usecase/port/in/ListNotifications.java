package ru.vivt.creditpipeline.notifications.usecase.port.in;

import java.util.List;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;

/** Входной порт сценария «список уведомлений пользователя». */
public interface ListNotifications {

    List<Notification> list(long userId);
}
