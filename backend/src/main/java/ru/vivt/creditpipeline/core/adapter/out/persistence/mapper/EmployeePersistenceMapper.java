package ru.vivt.creditpipeline.core.adapter.out.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.EmployeeEntity;
import ru.vivt.creditpipeline.core.domain.model.Employee;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        uses = UserPersistenceMapper.class)
public interface EmployeePersistenceMapper {

    Employee toDomain(EmployeeEntity entity);
}
