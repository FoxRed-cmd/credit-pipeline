package ru.vivt.creditpipeline.core.adapter.out.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.BorrowerProfileEntity;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface BorrowerProfilePersistenceMapper {

    @Mapping(target = "applicationId", source = "application.id")
    BorrowerProfile toDomain(BorrowerProfileEntity entity);
}
