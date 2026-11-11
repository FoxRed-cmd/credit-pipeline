package ru.vivt.creditpipeline.accounts.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.accounts.adapter.persistence.entity.UserEntity;
import ru.vivt.creditpipeline.accounts.domain.model.User;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface UserPersistenceMapper {

    User toDomain(UserEntity entity);
}
