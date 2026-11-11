package ru.vivt.creditpipeline.clients.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.clients.adapter.persistence.entity.ClientEntity;
import ru.vivt.creditpipeline.clients.domain.model.Client;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ClientPersistenceMapper {

    Client toDomain(ClientEntity entity);
}
