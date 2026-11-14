package ru.vivt.creditpipeline.notifications.adapter.web.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.DeliveryDto;
import ru.vivt.creditpipeline.api.model.DeliveryStatus;
import ru.vivt.creditpipeline.api.model.NotificationChannel;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;

/** Переводит доменную доставку в сгенерированный контракт админки. */
@Component
public class DeliveryWebMapper {

    public DeliveryDto toDto(NotificationDelivery delivery) {
        DeliveryDto dto = new DeliveryDto(
                delivery.id(),
                delivery.notificationId(),
                NotificationChannel.valueOf(delivery.channel().name()),
                DeliveryStatus.valueOf(delivery.status().name()),
                delivery.attempts(),
                delivery.nextAttemptAt());
        dto.setLastError(delivery.lastError());
        dto.setSentAt(delivery.sentAt());
        return dto;
    }
}
