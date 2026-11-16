package ru.vivt.creditpipeline.notifications.usecase.port.in;

import ru.vivt.creditpipeline.notifications.usecase.command.SendTransactionalEmailCommand;

/**
 * Входной порт транзакционного письма: пишет задание в outbox в транзакции вызывающего
 * (ADR 0011, ADR 0023). В личный список «Уведомления» такое письмо не попадает.
 */
public interface SendTransactionalEmail {

    void send(SendTransactionalEmailCommand command);
}
