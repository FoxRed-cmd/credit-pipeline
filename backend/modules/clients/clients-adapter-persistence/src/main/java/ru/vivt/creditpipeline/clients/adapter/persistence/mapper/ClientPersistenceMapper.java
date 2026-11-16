package ru.vivt.creditpipeline.clients.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.clients.adapter.persistence.entity.ClientEntity;
import ru.vivt.creditpipeline.clients.domain.model.Client;

/**
 * {@code Client} — запись с методами копирования {@code with*} на один аргумент; MapStruct
 * принимает их за fluent-сеттеры, поэтому в маппинге сущности они явно игнорируются.
 */
@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ClientPersistenceMapper {

    @Mapping(target = "withDocumentsVerifiedAt", ignore = true)
    @Mapping(target = "withDocumentsChangedAt", ignore = true)
    @Mapping(target = "withProfileLockedAt", ignore = true)
    Client toDomain(ClientEntity entity);
}
