package ru.vivt.creditpipeline.notifications.adapter.event;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.vivt.creditpipeline.accounts.api.port.SpecialistDirectory;
import ru.vivt.creditpipeline.applications.api.event.ApplicationStatusChangedEvent;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;

/**
 * Смена статуса превращается в личные уведомления клиента и специалистов. Слушатель
 * работает после коммита перехода: если транзакция откатилась, уведомлений не будет.
 */
@Component
public class StatusChangedListener {

    private static final Map<String, String> STATUS_LABELS = Map.ofEntries(
            Map.entry("DRAFT", "черновик"),
            Map.entry("SUBMITTED", "отправлена"),
            Map.entry("DOCUMENT_CHECK", "проверка документов"),
            Map.entry("NEEDS_DOCUMENTS", "нужны документы"),
            Map.entry("SCORING", "скоринг"),
            Map.entry("UNDER_REVIEW", "на рассмотрении"),
            Map.entry("APPROVED", "одобрена"),
            Map.entry("REJECTED", "отказ банка"),
            Map.entry("CANCELLED", "отказ клиента"),
            Map.entry("EXPIRED", "срок истёк"),
            Map.entry("CONTRACT_SIGNED", "договор подписан"),
            Map.entry("ISSUED", "кредит выдан"));

    private final CreateNotification createNotification;
    private final ClientDirectory clients;
    private final SpecialistDirectory specialists;

    public StatusChangedListener(
            CreateNotification createNotification, ClientDirectory clients, SpecialistDirectory specialists) {
        this.createNotification = createNotification;
        this.clients = clients;
        this.specialists = specialists;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onStatusChanged(ApplicationStatusChangedEvent event) {
        String label = STATUS_LABELS.getOrDefault(event.status(), event.status());
        Set<Long> clientRecipients = new LinkedHashSet<>();
        clients.findById(event.clientId()).map(ClientProfile::userId).ifPresent(clientRecipients::add);

        // «Нужны документы» клиенту приходит отдельным, более подробным
        // DOCUMENTS_REQUESTED из DocumentsRequestedListener. Решение (DECISION_MADE) и готовый
        // договор (CONTRACT_READY) тоже пишут отдельные слушатели, поэтому клиенту не дублируем
        // их общим STATUS_CHANGED. Специалисты получают STATUS_CHANGED на каждый переход.
        if (!"NEEDS_DOCUMENTS".equals(event.status())
                && !"APPROVED".equals(event.status())
                && !"REJECTED".equals(event.status())) {
            for (long userId : clientRecipients) {
                createNotification.create(new CreateNotificationCommand(
                        userId,
                        event.applicationId(),
                        NotificationType.STATUS_CHANGED,
                        clientSubject(event, label),
                        clientBody(event, label)));
            }
        }
        for (long userId : specialists.findUserIds()) {
            if (clientRecipients.contains(userId)) {
                continue;
            }
            createNotification.create(new CreateNotificationCommand(
                    userId,
                    event.applicationId(),
                    NotificationType.STATUS_CHANGED,
                    "Заявка %s: %s".formatted(event.number(), label),
                    specialistBody(event, label)));
        }
    }

    private static String clientSubject(ApplicationStatusChangedEvent event, String label) {
        return switch (event.status()) {
            case "CANCELLED" -> "Отказ по заявке %s принят".formatted(event.number());
            case "EXPIRED" -> "Срок одобрения по заявке %s истёк".formatted(event.number());
            default -> "Статус заявки %s: %s".formatted(event.number(), label);
        };
    }

    private static String clientBody(ApplicationStatusChangedEvent event, String label) {
        return switch (event.status()) {
            case "CANCELLED" ->
                "Вы отказались от предложения. Заявка %s закрыта, для новой попытки подайте новую заявку."
                        .formatted(event.number());
            case "EXPIRED" ->
                "Срок действия одобрения по заявке %s истёк. Для новой попытки подайте новую заявку."
                        .formatted(event.number());
            default -> "Заявка %s перешла в статус «%s».".formatted(event.number(), label);
        };
    }

    private static String specialistBody(ApplicationStatusChangedEvent event, String label) {
        return switch (event.status()) {
            case "CANCELLED" -> "Клиент отказался от предложения — заявка %s закрыта.".formatted(event.number());
            case "EXPIRED" -> "Срок одобрения истёк — заявка %s закрыта.".formatted(event.number());
            case "UNDER_REVIEW" -> "Заявка %s передана на ручное рассмотрение.".formatted(event.number());
            default -> "Заявка %s перешла в статус «%s».".formatted(event.number(), label);
        };
    }
}
