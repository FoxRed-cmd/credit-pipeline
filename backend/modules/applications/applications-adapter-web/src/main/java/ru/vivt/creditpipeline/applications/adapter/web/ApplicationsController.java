package ru.vivt.creditpipeline.applications.adapter.web;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.ApplicationsApi;
import ru.vivt.creditpipeline.api.model.ApplicationCardDto;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationListItemDto;
import ru.vivt.creditpipeline.api.model.ApplicationsListApplications200Response;
import ru.vivt.creditpipeline.api.model.BorrowerProfileDto;
import ru.vivt.creditpipeline.api.model.ConfirmIdentityRequest;
import ru.vivt.creditpipeline.api.model.ContractDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.DecisionDto;
import ru.vivt.creditpipeline.api.model.DecisionRequest;
import ru.vivt.creditpipeline.api.model.DeclineApplicationRequest;
import ru.vivt.creditpipeline.api.model.IdentityChallengeDto;
import ru.vivt.creditpipeline.api.model.IdentityVerificationDto;
import ru.vivt.creditpipeline.api.model.RequestDocumentsRequest;
import ru.vivt.creditpipeline.api.model.ScoringResultDto;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;
import ru.vivt.creditpipeline.applications.adapter.web.mapper.ApplicationsWebMapper;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DecisionMode;
import ru.vivt.creditpipeline.applications.usecase.port.in.CreateApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.DeclineContractUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.GetApplicationCardUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.IssueApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.ListApplicationsUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.RequestDocumentsUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.RerunScoringUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.SignContractUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.SubmitApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.UpdateApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.UpsertBorrowerProfileUseCase;
import ru.vivt.creditpipeline.applications.usecase.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationCard;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationPage;
import ru.vivt.creditpipeline.decision.api.port.MakeManualDecision;
import ru.vivt.creditpipeline.identity.api.port.ConfirmIdentityVerification;
import ru.vivt.creditpipeline.identity.api.port.StartIdentityVerification;

@RestController
public class ApplicationsController implements ApplicationsApi {

    private final CreateApplicationUseCase createApplication;
    private final ListApplicationsUseCase listApplications;
    private final GetApplicationCardUseCase getApplicationCard;
    private final UpdateApplicationUseCase updateApplication;
    private final UpsertBorrowerProfileUseCase upsertBorrowerProfile;
    private final SubmitApplicationUseCase submitApplication;
    private final StartIdentityVerification startIdentityVerification;
    private final ConfirmIdentityVerification confirmIdentityVerification;
    private final SignContractUseCase signContract;
    private final DeclineContractUseCase declineContract;
    private final IssueApplicationUseCase issueApplication;
    private final RequestDocumentsUseCase requestDocuments;
    private final RerunScoringUseCase rerunScoring;
    private final MakeManualDecision makeManualDecision;
    private final ApplicationsWebMapper mapper;
    private final HttpServletRequest request;

    public ApplicationsController(
            CreateApplicationUseCase createApplication,
            ListApplicationsUseCase listApplications,
            GetApplicationCardUseCase getApplicationCard,
            UpdateApplicationUseCase updateApplication,
            UpsertBorrowerProfileUseCase upsertBorrowerProfile,
            SubmitApplicationUseCase submitApplication,
            StartIdentityVerification startIdentityVerification,
            ConfirmIdentityVerification confirmIdentityVerification,
            SignContractUseCase signContract,
            DeclineContractUseCase declineContract,
            IssueApplicationUseCase issueApplication,
            RequestDocumentsUseCase requestDocuments,
            RerunScoringUseCase rerunScoring,
            MakeManualDecision makeManualDecision,
            ApplicationsWebMapper mapper,
            HttpServletRequest request) {
        this.createApplication = createApplication;
        this.listApplications = listApplications;
        this.getApplicationCard = getApplicationCard;
        this.updateApplication = updateApplication;
        this.upsertBorrowerProfile = upsertBorrowerProfile;
        this.submitApplication = submitApplication;
        this.startIdentityVerification = startIdentityVerification;
        this.confirmIdentityVerification = confirmIdentityVerification;
        this.signContract = signContract;
        this.declineContract = declineContract;
        this.issueApplication = issueApplication;
        this.requestDocuments = requestDocuments;
        this.rerunScoring = rerunScoring;
        this.makeManualDecision = makeManualDecision;
        this.mapper = mapper;
        this.request = request;
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationsListApplications200Response> applicationsListApplications(
            Integer page,
            Integer size,
            String sort,
            String scope,
            List<ru.vivt.creditpipeline.api.model.ApplicationStatus> status,
            LocalDate createdFrom,
            LocalDate createdTo,
            String clientName,
            ru.vivt.creditpipeline.api.model.DecisionMode mode) {
        ApplicationPage result = listApplications.list(new ListApplicationsQuery(
                page == null ? 0 : page,
                size == null ? 20 : size,
                sort,
                scope,
                status == null
                        ? List.of()
                        : status.stream()
                                .map(value -> ApplicationStatus.valueOf(value.name()))
                                .toList(),
                createdFrom,
                createdTo,
                clientName,
                mode == null ? null : DecisionMode.valueOf(mode.name())));
        List<ApplicationListItemDto> content =
                result.content().stream().map(mapper::toListItem).toList();
        return ResponseEntity.ok(new ApplicationsListApplications200Response(
                content, result.page(), result.size(), result.totalElements(), result.totalPages()));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsCreateApplication(CreateApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toDto(createApplication.create(mapper.toCreateCommand(request))));
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationCardDto> applicationsGetApplication(Long id) {
        ApplicationCard card = getApplicationCard.get(id);
        ApplicationCardDto dto = mapper.toCard(card.application());
        dto.setClient(mapper.toClientDto(card.client()));
        dto.setHistory(card.history().stream().map(mapper::toStatusChange).toList());
        dto.setAllowedOperations(card.allowedOperations());
        dto.setDocuments(card.documents().stream().map(mapper::toDocumentDto).toList());
        if (card.contract() != null) {
            dto.setContract(mapper.toContract(card.contract()));
        }
        if (card.identityVerification() != null) {
            dto.setIdentityVerification(mapper.toIdentityVerification(card.identityVerification()));
        }
        if (card.profile() != null) {
            dto.setProfile(mapper.toBorrowerProfileDto(card.profile()));
        }
        if (card.latestScoring() != null) {
            dto.setLatestScoring(mapper.toScoringResult(card.latestScoring()));
        }
        if (card.decision() != null) {
            dto.setDecision(mapper.toDecision(card.decision()));
        }
        return ResponseEntity.ok(dto);
    }

    @Override
    @PreAuthorize("hasRole('OFFICER')")
    public ResponseEntity<ApplicationDto> applicationsRequestDocuments(Long id, RequestDocumentsRequest request) {
        return ResponseEntity.ok(mapper.toDto(requestDocuments.requestDocuments(
                id,
                request.getComment(),
                request.getDocumentTypes().stream().map(Enum::name).toList())));
    }

    @Override
    @PreAuthorize("hasRole('OFFICER')")
    public ResponseEntity<ScoringResultDto> applicationsRerunScoring(Long id) {
        return ResponseEntity.ok(mapper.toScoringResult(rerunScoring.rerun(id)));
    }

    @Override
    @PreAuthorize("hasRole('OFFICER')")
    public ResponseEntity<DecisionDto> applicationsMakeDecision(Long id, DecisionRequest decisionRequest) {
        return ResponseEntity.ok(
                mapper.toDecision(makeManualDecision.decide(id, mapper.toManualDecisionRequest(decisionRequest))));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsUpdateApplication(Long id, UpdateApplicationRequest request) {
        return ResponseEntity.ok(mapper.toDto(updateApplication.update(id, mapper.toUpdateCommand(request))));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<BorrowerProfileDto> applicationsUpsertBorrowerProfile(
            Long id, UpsertBorrowerProfileRequest request) {
        return ResponseEntity.ok(
                mapper.toBorrowerProfileDto(upsertBorrowerProfile.upsert(id, mapper.toCommand(request))));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsSubmitApplication(Long id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(mapper.toDto(submitApplication.submit(id)));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<IdentityChallengeDto> applicationsStartIdentityVerification(Long id) {
        return ResponseEntity.ok(mapper.toChallenge(startIdentityVerification.start(id, clientIp())));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<IdentityVerificationDto> applicationsConfirmIdentityVerification(
            Long id, ConfirmIdentityRequest confirmIdentityRequest) {
        return ResponseEntity.ok(mapper.toIdentityVerification(
                confirmIdentityVerification.confirm(id, confirmIdentityRequest.getCode(), clientIp())));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ContractDto> applicationsSignContract(Long id) {
        return ResponseEntity.ok(mapper.toContract(signContract.sign(id)));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsDeclineApplication(
            Long id, DeclineApplicationRequest declineApplicationRequest) {
        return ResponseEntity.ok(mapper.toDto(declineContract.decline(id, declineApplicationRequest.getReason())));
    }

    @Override
    @PreAuthorize("hasAnyRole('OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationDto> applicationsIssueApplication(Long id) {
        return ResponseEntity.ok(mapper.toDto(issueApplication.issue(id)));
    }

    private String clientIp() {
        String remote = request.getRemoteAddr();
        return remote.length() <= 45 ? remote : remote.substring(0, 45);
    }
}
