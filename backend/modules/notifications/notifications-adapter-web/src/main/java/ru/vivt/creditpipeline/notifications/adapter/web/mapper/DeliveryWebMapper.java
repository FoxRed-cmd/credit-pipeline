package ru.vivt.creditpipeline.notifications.adapter.web.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.DeliveryDto;
import ru.vivt.creditpipeline.api.model.DeliveryStatus;
import ru.vivt.creditpipeline.api.model.NotificationChannel;
import ru.vivt.creditpipeline.api.model.NotificationType;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryChannel;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryView;

/** Переводит доменную доставку в сгенерированный контракт админки. */
@Component
public class DeliveryWebMapper {

    public DeliveryDto toDto(DeliveryView view) {
        var delivery = view.delivery();
        DeliveryDto dto = new DeliveryDto(
                delivery.id(),
                delivery.notificationId(),
                type(view.notificationType()),
                view.recipientEmail(),
                channel(delivery.channel()),
                status(delivery.status()),
                delivery.attempts(),
                delivery.nextAttemptAt());
        dto.setLastError(delivery.lastError());
        dto.setSentAt(delivery.sentAt());
        return dto;
    }

    /** Фильтр приходит из контракта; в доменном слое остаётся доменный enum. */
    public ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus toDomain(DeliveryStatus status) {
        return status == null
                ? null
                : ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus.valueOf(status.name());
    }

    /** Исчерпывающие switch: новый доменный статус ломает компиляцию, а не запрос. */
    private static NotificationChannel channel(DeliveryChannel channel) {
        return switch (channel) {
            case EMAIL -> NotificationChannel.EMAIL;
            case SMS -> NotificationChannel.SMS;
        };
    }

    private static DeliveryStatus status(ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus status) {
        return switch (status) {
            case PENDING -> DeliveryStatus.PENDING;
            case SENDING -> DeliveryStatus.SENDING;
            case SENT -> DeliveryStatus.SENT;
            case FAILED -> DeliveryStatus.FAILED;
            case DEAD -> DeliveryStatus.DEAD;
        };
    }

    private static NotificationType type(ru.vivt.creditpipeline.notifications.domain.model.NotificationType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case STATUS_CHANGED -> NotificationType.STATUS_CHANGED;
            case DOCUMENTS_REQUESTED -> NotificationType.DOCUMENTS_REQUESTED;
            case DECISION_MADE -> NotificationType.DECISION_MADE;
            case CONTRACT_READY -> NotificationType.CONTRACT_READY;
        };
    }
}
