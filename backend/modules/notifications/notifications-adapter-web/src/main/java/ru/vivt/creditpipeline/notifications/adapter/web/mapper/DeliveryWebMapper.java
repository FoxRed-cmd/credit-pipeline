package ru.vivt.creditpipeline.notifications.adapter.web.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.DeliveryDto;
import ru.vivt.creditpipeline.api.model.DeliveryStatus;
import ru.vivt.creditpipeline.api.model.NotificationChannel;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryChannel;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;

/** Переводит доменную доставку в сгенерированный контракт админки. */
@Component
public class DeliveryWebMapper {

    public DeliveryDto toDto(NotificationDelivery delivery) {
        DeliveryDto dto = new DeliveryDto(
                delivery.id(),
                delivery.notificationId(),
                channel(delivery.channel()),
                status(delivery.status()),
                delivery.attempts(),
                delivery.nextAttemptAt());
        dto.setLastError(delivery.lastError());
        dto.setSentAt(delivery.sentAt());
        return dto;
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
}
