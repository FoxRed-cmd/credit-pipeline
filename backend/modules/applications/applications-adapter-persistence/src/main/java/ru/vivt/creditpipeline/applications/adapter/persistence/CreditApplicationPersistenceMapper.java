package ru.vivt.creditpipeline.applications.adapter.persistence;

import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface CreditApplicationPersistenceMapper {

    CreditApplication toDomain(CreditApplicationEntity entity);
}
