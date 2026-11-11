package ru.vivt.creditpipeline.core.adapter.out.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        uses = ClientPersistenceMapper.class)
public interface CreditApplicationPersistenceMapper {

    CreditApplication toDomain(CreditApplicationEntity entity);
}
