package ru.vivt.creditpipeline.clients.adapter.web.mapper;

import java.time.OffsetDateTime;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.command.UpdateClientProfileCommand;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ClientProfileWebMapper {

    /** {@code now} нужен для вычисляемого признака актуальности документов (ADR 0024). */
    @Mapping(target = "documentsCurrent", expression = "java(client.documentsCurrent(now))")
    ClientProfileDto toDto(Client client, OffsetDateTime now);

    UpdateClientProfileCommand toCommand(ClientProfileDto dto);
}
