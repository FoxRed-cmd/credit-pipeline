package ru.vivt.creditpipeline.applications.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface CreditApplicationPersistenceMapper {

    CreditApplication toDomain(CreditApplicationEntity entity);
}
