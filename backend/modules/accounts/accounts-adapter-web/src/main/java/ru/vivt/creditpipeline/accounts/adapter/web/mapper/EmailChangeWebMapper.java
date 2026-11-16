package ru.vivt.creditpipeline.accounts.adapter.web.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.accounts.usecase.result.EmailChangeConfirmation;
import ru.vivt.creditpipeline.api.model.EmailChangeConfirmationDto;

/** Ответ подтверждения смены почты: единственное поле {@code email} совпадает по имени. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface EmailChangeWebMapper {

    EmailChangeConfirmationDto toDto(EmailChangeConfirmation confirmation);
}
