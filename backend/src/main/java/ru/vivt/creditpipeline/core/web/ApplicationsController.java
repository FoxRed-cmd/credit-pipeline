package ru.vivt.creditpipeline.core.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.ApplicationsApi;
import ru.vivt.creditpipeline.api.model.ApplicationDto;
import ru.vivt.creditpipeline.api.model.CreateApplicationRequest;
import ru.vivt.creditpipeline.core.CreditApplicationService;

@RestController
public class ApplicationsController implements ApplicationsApi {

    private final CreditApplicationService applications;

    public ApplicationsController(CreditApplicationService applications) {
        this.applications = applications;
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApplicationDto> applicationsCreateApplication(
            CreateApplicationRequest createApplicationRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(applications.createApplication(createApplicationRequest));
    }
}
