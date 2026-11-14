package ru.vivt.creditpipeline.notifications.usecase.port.in;

import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

/** Входной порт сценария «список уведомлений пользователя». */
public interface ListNotifications {

    /** Уведомления пользователя, новые первыми; страница нумеруется с нуля. */
    NotificationPage list(long userId, int page, int size);
}
