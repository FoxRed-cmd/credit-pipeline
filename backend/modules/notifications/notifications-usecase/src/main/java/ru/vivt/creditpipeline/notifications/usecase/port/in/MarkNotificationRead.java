package ru.vivt.creditpipeline.notifications.usecase.port.in;

/** Входной порт сценария «отметить уведомление прочитанным». */
public interface MarkNotificationRead {

    /**
     * Отмечает уведомление пользователя прочитанным. Повторный вызов идемпотентен.
     *
     * @throws ru.vivt.creditpipeline.notifications.usecase.error.NotificationNotFoundException
     *     если уведомления нет или оно принадлежит другому пользователю
     */
    void markRead(long userId, long notificationId);
}
