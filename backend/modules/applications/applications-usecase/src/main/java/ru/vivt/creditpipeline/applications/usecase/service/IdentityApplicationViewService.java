package ru.vivt.creditpipeline.applications.usecase.service;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.identity.api.model.IdentityApplicationState;
import ru.vivt.creditpipeline.identity.api.port.IdentityApplicationView;

/** Read-модель заявки для модуля подтверждения личности. */
@Service
@Transactional(readOnly = true)
public class IdentityApplicationViewService implements IdentityApplicationView {

    private final CreditApplicationRepository applications;

    public IdentityApplicationViewService(CreditApplicationRepository applications) {
        this.applications = applications;
    }

    @Override
    public Optional<IdentityApplicationState> find(long applicationId) {
        return applications
                .findById(applicationId)
                .map(application -> new IdentityApplicationState(
                        application.id(),
                        application.clientId(),
                        application.status().name(),
                        application.approvalExpiresAt()));
    }
}
