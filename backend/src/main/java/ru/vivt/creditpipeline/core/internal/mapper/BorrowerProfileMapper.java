package ru.vivt.creditpipeline.core.internal.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.BorrowerProfileDto;
import ru.vivt.creditpipeline.core.internal.entity.BorrowerProfileEntity;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface BorrowerProfileMapper {

    BorrowerProfileDto toDto(BorrowerProfileEntity entity);
}
