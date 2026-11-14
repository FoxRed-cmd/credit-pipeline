package ru.vivt.creditpipeline.notifications.adapter.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.vivt.creditpipeline.applications.api.event.ApplicationDecisionMadeEvent;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;

/**
 * Финальное решение по заявке — отдельное клиентское письмо {@code DECISION_MADE}. Смена
 * статуса больше не дублирует его: для {@code APPROVED}/{@code REJECTED} клиенту пишет
 * только этот слушатель. Специалисты по-прежнему получают {@code STATUS_CHANGED}.
 */
@Component
public class DecisionMadeListener {

    private final CreateNotification createNotification;
    private final ClientDirectory clients;

    public DecisionMadeListener(CreateNotification createNotification, ClientDirectory clients) {
        this.createNotification = createNotification;
        this.clients = clients;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onDecisionMade(ApplicationDecisionMadeEvent event) {
        clients.findById(event.clientId())
                .map(ClientProfile::userId)
                .ifPresent(userId -> createNotification.create(new CreateNotificationCommand(
                        userId, event.applicationId(), NotificationType.DECISION_MADE, subject(event), body(event))));
    }

    private static String subject(ApplicationDecisionMadeEvent event) {
        return event.approved()
                ? "Заявка %s одобрена".formatted(event.number())
                : "Решение по заявке %s".formatted(event.number());
    }

    private static String body(ApplicationDecisionMadeEvent event) {
        if (event.approved()) {
            return "Банк одобрил заявку %s. Договор доступен в карточке заявки.".formatted(event.number());
        }
        String reason = event.reason() == null || event.reason().isBlank()
                ? "Причина указана в карточке заявки."
                : "Причина: %s.".formatted(event.reason());
        return "Банк отказал по заявке %s. %s".formatted(event.number(), reason);
    }
}
