package ru.vivt.creditpipeline.notifications.adapter.web;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.vivt.creditpipeline.api.model.NotificationDto;
import ru.vivt.creditpipeline.notifications.adapter.web.mapper.NotificationWebMapper;
import ru.vivt.creditpipeline.notifications.usecase.event.NotificationCreatedEvent;

/**
 * Личное уведомление доставляется по имени учётной записи в {@code /user/queue/notifications}.
 * Интерфейс по сообщению перезапрашивает список: тело сокета не заменяет REST.
 */
@Component
public class NotificationBroadcastListener {

    private final SimpMessagingTemplate messaging;
    private final NotificationWebMapper mapper;

    public NotificationBroadcastListener(SimpMessagingTemplate messaging, NotificationWebMapper mapper) {
        this.messaging = messaging;
        this.mapper = mapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        NotificationDto dto = mapper.toDto(event.notification());
        messaging.convertAndSendToUser(Long.toString(event.notification().userId()), "/queue/notifications", dto);
    }
}
