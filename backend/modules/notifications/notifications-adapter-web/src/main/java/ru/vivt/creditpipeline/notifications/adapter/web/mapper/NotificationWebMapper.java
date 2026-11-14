package ru.vivt.creditpipeline.notifications.adapter.web.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.NotificationDto;
import ru.vivt.creditpipeline.api.model.NotificationType;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;

/** Переводит доменное уведомление в сгенерированный контракт. */
@Component
public class NotificationWebMapper {

    public NotificationDto toDto(Notification notification) {
        NotificationDto dto = new NotificationDto(
                notification.id(),
                NotificationType.valueOf(notification.type().name()),
                notification.subject(),
                notification.body(),
                notification.createdAt());
        dto.setApplicationId(notification.applicationId());
        dto.setReadAt(notification.readAt());
        return dto;
    }
}
