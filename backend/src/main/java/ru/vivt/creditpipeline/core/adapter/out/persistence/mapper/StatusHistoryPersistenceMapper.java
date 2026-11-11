package ru.vivt.creditpipeline.core.adapter.out.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.ApplicationStatusHistoryEntity;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface StatusHistoryPersistenceMapper {

    @Mapping(target = "applicationId", source = "application.id")
    @Mapping(target = "from", source = "fromStatus")
    @Mapping(target = "to", source = "toStatus")
    @Mapping(target = "changedByEmail", source = "changedBy.email")
    StatusHistory toDomain(ApplicationStatusHistoryEntity entity);
}
