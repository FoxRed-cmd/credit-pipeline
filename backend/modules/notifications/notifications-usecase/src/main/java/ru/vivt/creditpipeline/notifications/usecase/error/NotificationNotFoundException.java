package ru.vivt.creditpipeline.notifications.usecase.error;

/**
 * Уведомление не найдено или принадлежит другому пользователю: API отвечает
 * {@code 404 /errors/not-found} и не раскрывает существование чужой строки.
 */
public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException() {
        super("Уведомление не найдено");
    }
}
