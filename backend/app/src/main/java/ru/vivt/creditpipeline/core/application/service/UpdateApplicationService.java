package ru.vivt.creditpipeline.core.application.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.core.application.command.UpdateApplicationCommand;
import ru.vivt.creditpipeline.core.application.port.in.UpdateApplicationUseCase;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.application.validation.ApplicationRequestValidator;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.Money;

@Service
@Transactional
public class UpdateApplicationService implements UpdateApplicationUseCase {

    private final CurrentUserService currentUserService;
    private final ApplicationAccessService access;
    private final CreditApplicationRepository applications;
    private final ApplicationRequestValidator validator;
    private final Clock clock;

    public UpdateApplicationService(
            CurrentUserService currentUserService,
            ApplicationAccessService access,
            CreditApplicationRepository applications,
            ApplicationRequestValidator validator,
            Clock clock) {
        this.currentUserService = currentUserService;
        this.access = access;
        this.applications = applications;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public CreditApplication update(long id, UpdateApplicationCommand command) {
        CurrentUser account = currentUserService.requireCurrentUser();
        CreditApplication application = access.requireOwned(id, account);
        if (application.status() != ApplicationStatus.DRAFT) {
            throw new InvalidStatusTransitionException("Редактировать можно только черновик заявки");
        }

        Map<String, String> errors = validator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        return applications.save(application.withTerms(
                Money.of(command.amount()),
                command.termMonths(),
                command.purpose().trim(),
                OffsetDateTime.now(clock)));
    }
}
