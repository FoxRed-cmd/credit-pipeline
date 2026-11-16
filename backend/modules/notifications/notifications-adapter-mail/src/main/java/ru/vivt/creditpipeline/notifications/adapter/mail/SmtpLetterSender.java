package ru.vivt.creditpipeline.notifications.adapter.mail;

import jakarta.mail.MessagingException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.MailProperties;

/**
 * Собирает и отправляет HTML-письмо через Spring Mail: один шов для обычных уведомлений и
 * транзакционных писем, различаются они только шаблоном. Ошибки транспорта вылетают как
 * runtime-исключения, их ловит outbox и превращает в {@code FAILED} с паузой перед повтором.
 */
@Component
class SmtpLetterSender {

    private final JavaMailSender mailSender;
    private final MailProperties properties;

    SmtpLetterSender(JavaMailSender mailSender, MailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    void send(String to, String subject, String html) {
        MimeMessageHelper message = new MimeMessageHelper(mailSender.createMimeMessage(), "UTF-8");
        try {
            message.setFrom(properties.from());
            message.setTo(to);
            message.setSubject(subject);
            message.setText(html, true);
        } catch (MessagingException failure) {
            throw new MailPreparationException("Не удалось собрать письмо для " + to, failure);
        }
        mailSender.send(message.getMimeMessage());
    }
}
