package ru.vivt.creditpipeline.notifications.adapter.event;

import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.api.event.EmailChangedEvent;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;
import ru.vivt.creditpipeline.notifications.usecase.command.SendTransactionalEmailCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.SendTransactionalEmail;

/**
 * «Почта изменена» уходит на прежний адрес: после смены он перестаёт быть логином, и владелец
 * старого ящика должен узнать об этом (ADR 0023). Письмо пишется в той же транзакции, что и
 * смена адреса, но в личном списке уведомлений не появляется.
 */
@Component
public class EmailChangedListener {

    private final SendTransactionalEmail emails;

    public EmailChangedListener(SendTransactionalEmail emails) {
        this.emails = emails;
    }

    @EventListener
    public void onEmailChanged(EmailChangedEvent event) {
        emails.send(new SendTransactionalEmailCommand(
                event.oldEmail(),
                TransactionalEmailTemplate.EMAIL_CHANGED_NOTICE,
                Map.of("newEmail", event.newEmail())));
    }
}
