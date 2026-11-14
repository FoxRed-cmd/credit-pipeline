package ru.vivt.creditpipeline.notifications.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationEntity;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface NotificationPersistenceMapper {

    NotificationEntity toEntity(Notification notification);

    @Mapping(target = "markRead", ignore = true)
    Notification toDomain(NotificationEntity entity);
}
