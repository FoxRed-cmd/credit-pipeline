package ru.vivt.creditpipeline.notifications.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationDeliveryEntity;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface NotificationDeliveryPersistenceMapper {

    NotificationDeliveryEntity toEntity(NotificationDelivery delivery);

    @Mapping(target = "retryable", ignore = true)
    NotificationDelivery toDomain(NotificationDeliveryEntity entity);
}
