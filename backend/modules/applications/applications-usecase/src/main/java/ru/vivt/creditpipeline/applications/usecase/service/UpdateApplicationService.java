package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.command.UpdateApplicationCommand;
import ru.vivt.creditpipeline.applications.usecase.port.in.UpdateApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.validation.ApplicationRequestValidator;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.Money;

@Service
@Transactional
public class UpdateApplicationService implements UpdateApplicationUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final CreditApplicationRepository applications;
    private final ApplicationRequestValidator validator;
    private final Clock clock;

    public UpdateApplicationService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            CreditApplicationRepository applications,
            ApplicationRequestValidator validator,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.applications = applications;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public CreditApplication update(long id, UpdateApplicationCommand command) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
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
