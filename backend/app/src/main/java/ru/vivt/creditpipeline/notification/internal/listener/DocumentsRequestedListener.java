package ru.vivt.creditpipeline.notification.internal.listener;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.NotificationType;
import ru.vivt.creditpipeline.applications.api.DocumentTypeLabels;
import ru.vivt.creditpipeline.applications.api.event.DocumentsRequestedEvent;
import ru.vivt.creditpipeline.notification.internal.entity.NotificationEntity;
import ru.vivt.creditpipeline.notification.internal.repository.NotificationJpaRepository;

/**
 * Запрос документов превращается в уведомление клиенту. REST и WebSocket для уведомлений
 * появятся в тикете 08; строка в {@code notifications} уже создаётся здесь, в той же
 * транзакции, что и смена статуса.
 */
@Component
public class DocumentsRequestedListener {

    private final NotificationJpaRepository notifications;
    private final Clock clock;

    public DocumentsRequestedListener(NotificationJpaRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @EventListener
    public void onDocumentsRequested(DocumentsRequestedEvent event) {
        String subject = "Нужны документы по заявке " + event.applicationNumber();
        String body = "Загрузите в карточку заявки: " + DocumentTypeLabels.list(event.documentTypes()) + ".";
        notifications.save(new NotificationEntity(
                event.userId(),
                event.applicationId(),
                NotificationType.DOCUMENTS_REQUESTED,
                subject,
                body,
                OffsetDateTime.now(clock)));
    }
}
