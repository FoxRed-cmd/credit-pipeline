package ru.vivt.creditpipeline.notifications.adapter.mail;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.usecase.port.out.EmailSender;

/**
 * SMTP-реализация почтового шва: рендерит шаблон уведомления и отдаёт письмо общему
 * отправщику. Ошибки транспорта вылетают как runtime-исключения, их ловит outbox и
 * превращает в {@code FAILED} с паузой перед повтором.
 */
@Component
class SmtpEmailSender implements EmailSender {

    private final NotificationEmailRenderer renderer;
    private final SmtpLetterSender letters;

    SmtpEmailSender(NotificationEmailRenderer renderer, SmtpLetterSender letters) {
        this.renderer = renderer;
        this.letters = letters;
    }

    @Override
    public void send(EmailLetter letter) {
        letters.send(letter.to(), letter.subject(), renderer.render(letter));
    }
}
