package ru.vivt.creditpipeline.notifications.adapter.mail;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailSender;

/**
 * SMTP-реализация транзакционной почты: рендерит шаблон из {@code transactional/} и отдаёт
 * письмо общему отправщику. Ошибки транспорта вылетают как runtime-исключения, их ловит outbox
 * и превращает в {@code FAILED} с паузой перед повтором.
 */
@Component
class SmtpTransactionalEmailSender implements TransactionalEmailSender {

    private final TransactionalEmailRenderer renderer;
    private final SmtpLetterSender letters;

    SmtpTransactionalEmailSender(TransactionalEmailRenderer renderer, SmtpLetterSender letters) {
        this.renderer = renderer;
        this.letters = letters;
    }

    @Override
    public void send(TransactionalEmailLetter letter) {
        letters.send(
                letter.to(),
                renderer.subject(letter.template()),
                renderer.render(letter.template(), letter.parameters()));
    }
}
