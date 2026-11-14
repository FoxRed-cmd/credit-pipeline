package ru.vivt.creditpipeline.decision.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.CreditContractEntity;
import ru.vivt.creditpipeline.decision.domain.model.CreditContract;

@Mapper(componentModel = "spring")
public interface CreditContractPersistenceMapper {

    @Mapping(target = "number", source = "contractNumber")
    CreditContract toDomain(CreditContractEntity entity);
}
