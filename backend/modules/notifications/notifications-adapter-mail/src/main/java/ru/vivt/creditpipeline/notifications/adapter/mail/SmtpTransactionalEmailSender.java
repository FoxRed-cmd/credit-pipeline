package ru.vivt.creditpipeline.notifications.adapter.mail;

import jakarta.mail.MessagingException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.MailProperties;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailSender;

/**
 * SMTP-реализация транзакционной почты: рендерит шаблон из {@code transactional/} и отправляет
 * HTML-письмо. Ошибки транспорта вылетают как runtime-исключения, их ловит outbox и превращает
 * в {@code FAILED} с паузой перед повтором.
 */
@Component
class SmtpTransactionalEmailSender implements TransactionalEmailSender {

    private final JavaMailSender mailSender;
    private final TransactionalEmailRenderer renderer;
    private final MailProperties properties;

    SmtpTransactionalEmailSender(
            JavaMailSender mailSender, TransactionalEmailRenderer renderer, MailProperties properties) {
        this.mailSender = mailSender;
        this.renderer = renderer;
        this.properties = properties;
    }

    @Override
    public void send(TransactionalEmailLetter letter) {
        MimeMessageHelper message = new MimeMessageHelper(mailSender.createMimeMessage(), "UTF-8");
        try {
            message.setFrom(properties.from());
            message.setTo(letter.to());
            message.setSubject(renderer.subject(letter.template()));
            message.setText(renderer.render(letter.template(), letter.parameters(), letter.to()), true);
        } catch (MessagingException failure) {
            throw new MailPreparationException("Не удалось собрать письмо для " + letter.to(), failure);
        }
        mailSender.send(message.getMimeMessage());
    }
}
