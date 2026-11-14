package ru.vivt.creditpipeline.notifications.adapter.event;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;

/**
 * Общий шаг клиентских писем: по идентификатору профиля находит учётную запись и создаёт
 * уведомление. Тип, тема и текст остаются у конкретного слушателя.
 */
@Component
class ClientNotifier {

    private final CreateNotification createNotification;
    private final ClientDirectory clients;

    ClientNotifier(CreateNotification createNotification, ClientDirectory clients) {
        this.createNotification = createNotification;
        this.clients = clients;
    }

    void notify(long clientId, long applicationId, NotificationType type, String subject, String body) {
        clients.findById(clientId)
                .map(ClientProfile::userId)
                .ifPresent(userId -> createNotification.create(
                        new CreateNotificationCommand(userId, applicationId, type, subject, body)));
    }
}
