package ru.vivt.creditpipeline.core.adapter.in.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.ApplicationsApi;
import ru.vivt.creditpipeline.api.model.ApplicationCardDto;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationStatus;
import ru.vivt.creditpipeline.api.model.ApplicationListItemDto;
import ru.vivt.creditpipeline.api.model.ApplicationsListApplications200Response;
import ru.vivt.creditpipeline.api.model.BorrowerProfileDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;
import ru.vivt.creditpipeline.core.application.port.in.CreditApplicationUseCase;
import ru.vivt.creditpipeline.core.application.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.core.application.result.ApplicationCard;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;

@RestController
public class ApplicationsController implements ApplicationsApi {

    private final CreditApplicationUseCase applications;
    private final ApplicationsWebMapper mapper;

    public ApplicationsController(CreditApplicationUseCase applications, ApplicationsWebMapper mapper) {
        this.applications = applications;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationsListApplications200Response> applicationsListApplications(
            Integer page, Integer size, String sort, String scope, ApplicationStatus status) {
        ApplicationPage result = applications.list(new ListApplicationsQuery(
                page == null ? 0 : page,
                size == null ? 20 : size,
                sort,
                scope,
                status == null ? null : ru.vivt.creditpipeline.core.domain.model.ApplicationStatus.valueOf(status.name())));
        java.util.List<ApplicationListItemDto> content =
                result.content().stream().map(mapper::toListItem).toList();
        return ResponseEntity.ok(new ApplicationsListApplications200Response(
                content, result.page(), result.size(), result.totalElements(), result.totalPages()));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsCreateApplication(CreateApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toDto(applications.create(mapper.toCreateCommand(request))));
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationCardDto> applicationsGetApplication(Long id) {
        ApplicationCard card = applications.get(id);
        ApplicationCardDto dto = mapper.toCard(card.application());
        dto.setHistory(card.history().stream().map(mapper::toStatusChange).toList());
        dto.setAllowedOperations(card.allowedOperations());
        if (card.profile() != null) {
            dto.setProfile(mapper.toBorrowerProfileDto(card.profile()));
        }
        return ResponseEntity.ok(dto);
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsUpdateApplication(
            Long id, UpdateApplicationRequest request) {
        return ResponseEntity.ok(mapper.toDto(applications.update(id, mapper.toUpdateCommand(request))));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<BorrowerProfileDto> applicationsUpsertBorrowerProfile(
            Long id, UpsertBorrowerProfileRequest request) {
        return ResponseEntity.ok(mapper.toBorrowerProfileDto(
                applications.upsertBorrowerProfile(id, mapper.toCommand(request))));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsSubmitApplication(Long id) {
        return ResponseEntity.ok(mapper.toDto(applications.submit(id)));
    }
}
