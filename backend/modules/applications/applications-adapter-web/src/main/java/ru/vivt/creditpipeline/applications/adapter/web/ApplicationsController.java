package ru.vivt.creditpipeline.applications.adapter.web;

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
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;
import ru.vivt.creditpipeline.applications.adapter.web.mapper.ApplicationsWebMapper;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.usecase.port.in.CreateApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.GetApplicationCardUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.ListApplicationsUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.SubmitApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.UpdateApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.UpsertBorrowerProfileUseCase;
import ru.vivt.creditpipeline.applications.usecase.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationCard;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationPage;

@RestController
public class ApplicationsController implements ApplicationsApi {

    private final CreateApplicationUseCase createApplication;
    private final ListApplicationsUseCase listApplications;
    private final GetApplicationCardUseCase getApplicationCard;
    private final UpdateApplicationUseCase updateApplication;
    private final UpsertBorrowerProfileUseCase upsertBorrowerProfile;
    private final SubmitApplicationUseCase submitApplication;
    private final ApplicationsWebMapper mapper;

    public ApplicationsController(
            CreateApplicationUseCase createApplication,
            ListApplicationsUseCase listApplications,
            GetApplicationCardUseCase getApplicationCard,
            UpdateApplicationUseCase updateApplication,
            UpsertBorrowerProfileUseCase upsertBorrowerProfile,
            SubmitApplicationUseCase submitApplication,
            ApplicationsWebMapper mapper) {
        this.createApplication = createApplication;
        this.listApplications = listApplications;
        this.getApplicationCard = getApplicationCard;
        this.updateApplication = updateApplication;
        this.upsertBorrowerProfile = upsertBorrowerProfile;
        this.submitApplication = submitApplication;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationsListApplications200Response> applicationsListApplications(
            Integer page,
            Integer size,
            String sort,
            String scope,
            ru.vivt.creditpipeline.api.model.ApplicationStatus status) {
        ApplicationPage result = listApplications.list(new ListApplicationsQuery(
                page == null ? 0 : page,
                size == null ? 20 : size,
                sort,
                scope,
                status == null ? null : ApplicationStatus.valueOf(status.name())));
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
        if (card.profile() != null) {
            dto.setProfile(mapper.toBorrowerProfileDto(card.profile()));
        }
        return ResponseEntity.ok(dto);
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
}
