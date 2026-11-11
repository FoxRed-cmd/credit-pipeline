package ru.vivt.creditpipeline.notifications.adapter.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.event.DocumentsRequestedEvent;
import ru.vivt.creditpipeline.applications.api.model.DocumentTypeLabels;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;

/**
 * Запрос документов превращается в уведомление клиенту. Слушатель только собирает текст
 * и делегирует сценарию: REST и WebSocket для уведомлений появятся позже, а строка в
 * {@code notifications} создаётся в той же транзакции, что и смена статуса (ADR 0016).
 */
@Component
public class DocumentsRequestedListener {

    private final CreateNotification createNotification;

    public DocumentsRequestedListener(CreateNotification createNotification) {
        this.createNotification = createNotification;
    }

    @EventListener
    public void onDocumentsRequested(DocumentsRequestedEvent event) {
        String subject = "Нужны документы по заявке " + event.applicationNumber();
        String body = "Загрузите в карточку заявки: " + DocumentTypeLabels.list(event.documentTypes()) + ".";
        createNotification.create(new CreateNotificationCommand(
                event.userId(), event.applicationId(), NotificationType.DOCUMENTS_REQUESTED, subject, body));
    }
}
