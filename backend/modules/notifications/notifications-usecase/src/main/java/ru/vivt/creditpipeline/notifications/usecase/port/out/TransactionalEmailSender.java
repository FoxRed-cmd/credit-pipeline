package ru.vivt.creditpipeline.notifications.usecase.port.out;

import java.util.Map;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;

/**
 * Внешний шов транзакционной почты: адаптер рендерит шаблон и отправляет письмо через SMTP.
 * Ошибка отправки — исключение; outbox сам решит, когда повторить.
 */
public interface TransactionalEmailSender {

    void send(TransactionalEmailLetter letter);

    /** Получатель, шаблон и переменные, по которым рендерится письмо. */
    record TransactionalEmailLetter(String to, TransactionalEmailTemplate template, Map<String, String> parameters) {}
}
