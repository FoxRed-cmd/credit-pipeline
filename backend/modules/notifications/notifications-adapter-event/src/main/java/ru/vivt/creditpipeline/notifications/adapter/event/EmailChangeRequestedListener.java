package ru.vivt.creditpipeline.notifications.adapter.event;

import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.api.event.EmailChangeRequestedEvent;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;
import ru.vivt.creditpipeline.notifications.usecase.command.SendTransactionalEmailCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.SendTransactionalEmail;

/**
 * Запрос смены почты превращается в транзакционное письмо со ссылкой на новый адрес. Слушатель
 * работает в транзакции запроса, поэтому задание outbox и ожидание смены коммитятся вместе
 * (ADR 0011, ADR 0023). В списке «Уведомления» письма нет.
 */
@Component
public class EmailChangeRequestedListener {

    private final SendTransactionalEmail emails;

    public EmailChangeRequestedListener(SendTransactionalEmail emails) {
        this.emails = emails;
    }

    @EventListener
    public void onEmailChangeRequested(EmailChangeRequestedEvent event) {
        emails.send(new SendTransactionalEmailCommand(
                event.newEmail(),
                TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION,
                Map.of("token", event.token(), "newEmail", event.newEmail())));
    }
}
