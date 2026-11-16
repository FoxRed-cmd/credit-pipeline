package ru.vivt.creditpipeline.accounts.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.accounts.adapter.persistence.entity.PendingEmailChangeEntity;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PendingEmailChangePersistenceMapper {

    PendingEmailChangeEntity toEntity(PendingEmailChange change);

    @Mapping(target = "markUsed", ignore = true)
    PendingEmailChange toDomain(PendingEmailChangeEntity entity);
}
