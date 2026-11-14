package ru.vivt.creditpipeline.notifications.adapter.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.vivt.creditpipeline.applications.api.event.ApplicationApprovedEvent;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;

/**
 * Договор сформирован вместе с одобрением — клиент получает письмо {@code CONTRACT_READY}.
 * Письмо ведёт на карточку заявки (параметр {@code action=sign}), а не на presigned-ссылку:
 * та живёт пять минут и требует аутентификации в SPA (спека 03 §3.5).
 */
@Component
public class ContractReadyListener {

    private final CreateNotification createNotification;
    private final ClientDirectory clients;

    public ContractReadyListener(CreateNotification createNotification, ClientDirectory clients) {
        this.createNotification = createNotification;
        this.clients = clients;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onContractReady(ApplicationApprovedEvent event) {
        clients.findById(event.clientId())
                .map(ClientProfile::userId)
                .ifPresent(userId -> createNotification.create(new CreateNotificationCommand(
                        userId,
                        event.applicationId(),
                        NotificationType.CONTRACT_READY,
                        "Договор по заявке %s готов".formatted(event.number()),
                        "Договор готов к подписанию. Откройте карточку заявки %s и нажмите «Подписать»."
                                .formatted(event.number()))));
    }
}
