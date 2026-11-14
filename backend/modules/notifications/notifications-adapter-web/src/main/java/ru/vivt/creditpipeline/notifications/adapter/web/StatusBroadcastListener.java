package ru.vivt.creditpipeline.notifications.adapter.web;

import java.time.OffsetDateTime;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.vivt.creditpipeline.applications.api.event.ApplicationStatusChangedEvent;

/**
 * Смена статуса уходит в топик открытой карточки только после коммита: подписчик,
 * получив событие, перечитывает карточку через REST и видит закоммиченное состояние.
 */
@Component
public class StatusBroadcastListener {

    private final SimpMessagingTemplate messaging;

    public StatusBroadcastListener(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStatusChanged(ApplicationStatusChangedEvent event) {
        messaging.convertAndSend(
                "/topic/applications/" + event.applicationId(),
                new StatusChangedMessage("STATUS_CHANGED", event.applicationId(), event.status(), event.changedAt()));
    }

    /** Формат из спеки 03 §5: REST остаётся источником истины, сокет только сообщает о смене. */
    public record StatusChangedMessage(String type, long applicationId, String status, OffsetDateTime at) {}
}
