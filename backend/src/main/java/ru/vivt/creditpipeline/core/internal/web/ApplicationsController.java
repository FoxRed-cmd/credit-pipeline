package ru.vivt.creditpipeline.core.internal.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.ApplicationsApi;
import ru.vivt.creditpipeline.api.model.ApplicationCardDto;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.ApplicationStatus;
import ru.vivt.creditpipeline.api.model.ApplicationsListApplications200Response;
import ru.vivt.creditpipeline.api.model.BorrowerProfileDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpdateApplicationRequest;
import ru.vivt.creditpipeline.api.model.UpsertBorrowerProfileRequest;
import ru.vivt.creditpipeline.core.api.CreditApplicationService;

@RestController
public class ApplicationsController implements ApplicationsApi {

    private final CreditApplicationService applications;

    public ApplicationsController(CreditApplicationService applications) {
        this.applications = applications;
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationsListApplications200Response> applicationsListApplications(
            Integer page, Integer size, String sort, String scope, ApplicationStatus status) {
        return ResponseEntity.ok(
                applications.listApplications(page == null ? 0 : page, size == null ? 20 : size, sort, scope, status));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsCreateApplication(
            CreateApplicationRequest createApplicationRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(applications.createApplication(createApplicationRequest));
    }

    @Override
    @PreAuthorize("hasAnyRole('CLIENT', 'OFFICER', 'ADMIN')")
    public ResponseEntity<ApplicationCardDto> applicationsGetApplication(Long id) {
        return ResponseEntity.ok(applications.getApplication(id));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsUpdateApplication(
            Long id, UpdateApplicationRequest updateApplicationRequest) {
        return ResponseEntity.ok(applications.updateApplication(id, updateApplicationRequest));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<BorrowerProfileDto> applicationsUpsertBorrowerProfile(
            Long id, UpsertBorrowerProfileRequest upsertBorrowerProfileRequest) {
        return ResponseEntity.ok(applications.upsertBorrowerProfile(id, upsertBorrowerProfileRequest));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsSubmitApplication(Long id) {
        return ResponseEntity.ok(applications.submitApplication(id));
    }
}
