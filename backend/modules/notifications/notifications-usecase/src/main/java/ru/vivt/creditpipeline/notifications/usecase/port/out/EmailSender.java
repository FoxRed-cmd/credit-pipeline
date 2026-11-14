package ru.vivt.creditpipeline.notifications.usecase.port.out;

import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;

/**
 * Внешний шов почты: адаптер рендерит письмо по типу уведомления и шаблону и отправляет его
 * через SMTP. Ошибка отправки — исключение; outbox сам решит, когда повторить.
 */
public interface EmailSender {

    void send(EmailLetter letter);

    /** Получатель, тип уведомления и текст из строки {@code notifications}. */
    record EmailLetter(String to, NotificationType type, Long applicationId, String subject, String body) {}
}
