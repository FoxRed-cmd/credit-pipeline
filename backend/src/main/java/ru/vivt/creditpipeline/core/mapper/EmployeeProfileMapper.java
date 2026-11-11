package ru.vivt.creditpipeline.core.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.EmployeeProfileDto;
import ru.vivt.creditpipeline.core.entity.EmployeeEntity;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = org.mapstruct.NullValuePropertyMappingStrategy.IGNORE)
public interface EmployeeProfileMapper {

    EmployeeProfileDto toDto(EmployeeEntity entity);
}
