package ru.vivt.creditpipeline.applications.adapter.web.mapper;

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
import ru.vivt.creditpipeline.api.model.ContractDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.DecisionDto;
import ru.vivt.creditpipeline.api.model.DecisionRequest;
import ru.vivt.creditpipeline.api.model.DocumentDto;
import ru.vivt.creditpipeline.api.model.DocumentType;
import ru.vivt.creditpipeline.api.model.IdentityChallengeDto;
import ru.vivt.creditpipeline.api.model.IdentityVerificationDto;
import ru.vivt.creditpipeline.api.model.NotificationChannel;
import ru.vivt.creditpipeline.api.model.ScoringResultDto;
import ru.vivt.creditpipeline.api.model.StatusChangeDto;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;
import ru.vivt.creditpipeline.applications.api.model.DocumentSummary;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.usecase.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.applications.usecase.command.UpdateApplicationCommand;
import ru.vivt.creditpipeline.applications.usecase.command.UpsertBorrowerProfileCommand;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationListItem;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;
import ru.vivt.creditpipeline.decision.api.model.ManualDecisionRequest;
import ru.vivt.creditpipeline.identity.api.model.IdentityChallenge;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationResult;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationSummary;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ApplicationsWebMapper {

    ApplicationDto toDto(CreditApplication application);

    @Mapping(target = "id", source = "application.id")
    @Mapping(target = "number", source = "application.number")
    @Mapping(target = "clientName", source = "clientName")
    @Mapping(target = "amount", source = "application.amount")
    @Mapping(target = "termMonths", source = "application.termMonths")
    @Mapping(target = "status", source = "application.status")
    @Mapping(target = "score", source = "application.currentScore")
    @Mapping(target = "pdn", source = "application.currentPdn")
    @Mapping(target = "purpose", source = "application.purpose")
    @Mapping(target = "hasBorrowerProfile", source = "hasBorrowerProfile")
    @Mapping(target = "documentsVerifiedAt", source = "documentsVerifiedAt")
    @Mapping(target = "documentsCurrent", source = "documentsCurrent")
    @Mapping(target = "decisionMode", source = "application.decisionMode")
    @Mapping(target = "createdAt", source = "application.createdAt")
    @Mapping(target = "updatedAt", source = "application.updatedAt")
    @Mapping(target = "decidedAt", source = "application.decidedAt")
    ApplicationListItemDto toListItem(ApplicationListItem item);

    @Mapping(target = "fullName", expression = "java(client.fullName())")
    ClientDto toClientDto(ClientProfile client);

    @Mapping(target = "changedBy", source = "changedByEmail")
    StatusChangeDto toStatusChange(StatusHistory history);

    @Mapping(target = "client", ignore = true)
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

    CreateApplicationCommand toCreateCommand(CreateApplicationRequest request);

    UpdateApplicationCommand toUpdateCommand(UpdateApplicationRequest request);

    UpsertBorrowerProfileCommand toCommand(UpsertBorrowerProfileRequest request);

    IdentityChallengeDto toChallenge(IdentityChallenge challenge);

    @Mapping(target = "channel", source = "channel", qualifiedByName = "notificationChannel")
    IdentityVerificationDto toIdentityVerification(IdentityVerificationResult result);

    @Mapping(target = "channel", source = "channel", qualifiedByName = "notificationChannel")
    IdentityVerificationDto toIdentityVerification(IdentityVerificationSummary summary);

    ContractDto toContract(ContractSummary contract);

    ScoringResultDto toScoringResult(ScoringRunView scoring);

    DecisionDto toDecision(DecisionSummary decision);

    @Mapping(
            target = "approved",
            expression = "java(request.getDecision() == ru.vivt.creditpipeline.api.model.DecisionOutcome.APPROVED)")
    @Mapping(
            target = "approvedAmount",
            expression =
                    "java(request.getApprovedAmount() == null ? null : ru.vivt.creditpipeline.sharedkernel.Money.of(request.getApprovedAmount()))")
    ManualDecisionRequest toManualDecisionRequest(DecisionRequest request);

    @Named("documentType")
    default DocumentType documentType(String code) {
        return DocumentType.valueOf(code);
    }

    @Named("notificationChannel")
    default NotificationChannel notificationChannel(String code) {
        return NotificationChannel.valueOf(code);
    }
}
