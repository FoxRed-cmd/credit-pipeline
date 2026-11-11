package ru.vivt.creditpipeline.core.adapter.in.web;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.ApplicationCardDto;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationListItemDto;
import ru.vivt.creditpipeline.api.model.BorrowerProfileDto;
import ru.vivt.creditpipeline.api.model.ClientDto;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.DocumentDto;
import ru.vivt.creditpipeline.api.model.DocumentType;
import ru.vivt.creditpipeline.api.model.EmployeeProfileDto;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.api.model.StatusChangeDto;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;
import ru.vivt.creditpipeline.applications.api.DocumentSummary;
import ru.vivt.creditpipeline.core.application.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.core.application.command.UpdateApplicationCommand;
import ru.vivt.creditpipeline.core.application.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.core.application.command.UpsertBorrowerProfileCommand;
import ru.vivt.creditpipeline.core.application.result.MeView;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.Client;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.Employee;
import ru.vivt.creditpipeline.core.domain.model.PassportMasker;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ApplicationsWebMapper {

    ApplicationDto toDto(CreditApplication application);

    @Mapping(target = "clientName", source = "client", qualifiedByName = "clientFullName")
    @Mapping(target = "score", source = "currentScore")
    ApplicationListItemDto toListItem(CreditApplication application);

    @Mapping(target = "fullName", source = "client", qualifiedByName = "clientFullName")
    @Mapping(target = "passportMasked", source = "client.passportNumber", qualifiedByName = "maskedPassport")
    @Mapping(target = "email", source = "client.user.email")
    ClientDto toClientDto(Client client);

    @Mapping(target = "changedBy", source = "changedByEmail")
    StatusChangeDto toStatusChange(StatusHistory history);

    @Mapping(target = "profile", ignore = true)
    @Mapping(target = "latestScoring", ignore = true)
    @Mapping(target = "decision", ignore = true)
    @Mapping(target = "identityVerification", ignore = true)
    @Mapping(target = "contract", ignore = true)
    @Mapping(target = "documents", ignore = true)
    @Mapping(target = "history", ignore = true)
    @Mapping(target = "allowedOperations", ignore = true)
    ApplicationCardDto toCard(CreditApplication application);

    BorrowerProfileDto toBorrowerProfileDto(BorrowerProfile profile);

    @Mapping(target = "docType", source = "docType", qualifiedByName = "documentType")
    DocumentDto toDocumentDto(DocumentSummary summary);

    ClientProfileDto toClientProfileDto(Client client);

    EmployeeProfileDto toEmployeeProfileDto(Employee employee);

    @Mapping(target = "id", source = "user.id")
    @Mapping(target = "email", source = "user.email")
    @Mapping(target = "role", source = "user.role")
    @Mapping(target = "clientProfile", source = "client")
    @Mapping(target = "employeeProfile", source = "employee")
    MeDto toMeDto(MeView view);

    CreateApplicationCommand toCreateCommand(CreateApplicationRequest request);

    UpdateApplicationCommand toUpdateCommand(UpdateApplicationRequest request);

    UpsertBorrowerProfileCommand toCommand(UpsertBorrowerProfileRequest request);

    UpdateClientProfileCommand toCommand(ClientProfileDto dto);

    @Named("clientFullName")
    default String clientFullName(Client client) {
        return client.fullName();
    }

    @Named("maskedPassport")
    default String maskedPassport(String passportNumber) {
        return PassportMasker.mask(passportNumber);
    }

    @Named("documentType")
    default DocumentType documentType(String code) {
        return DocumentType.valueOf(code);
    }
}
