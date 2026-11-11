package ru.vivt.creditpipeline.core.application.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.core.application.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.core.application.port.in.CreateApplicationUseCase;
import ru.vivt.creditpipeline.core.application.port.out.ApplicationNumberGenerator;
import ru.vivt.creditpipeline.core.application.port.out.ClientRepository;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.application.validation.ApplicationRequestValidator;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.Client;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.Role;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;
import ru.vivt.creditpipeline.core.error.ProfileRequiredException;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.Money;

@Service
@Transactional
public class CreateApplicationService implements CreateApplicationUseCase {

    private final CurrentUserService currentUserService;
    private final ClientRepository clients;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationNumberGenerator numbers;
    private final ApplicationRequestValidator validator;
    private final Clock clock;

    public CreateApplicationService(
            CurrentUserService currentUserService,
            ClientRepository clients,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ApplicationNumberGenerator numbers,
            ApplicationRequestValidator validator,
            Clock clock) {
        this.currentUserService = currentUserService;
        this.clients = clients;
        this.applications = applications;
        this.history = history;
        this.numbers = numbers;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public CreditApplication create(CreateApplicationCommand command) {
        CurrentUser account = currentUserService.requireCurrentUser();
        if (account.role() != Role.CLIENT) {
            throw new AccessDeniedException("Создавать заявки может только клиент");
        }

        Map<String, String> errors = validator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        Client client = clients.findByUserId(account.id()).orElseThrow(ProfileRequiredException::new);
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication application = new CreditApplication(
                null,
                numbers.next(),
                client,
                Money.of(command.amount()),
                command.termMonths(),
                command.purpose().trim(),
                ApplicationStatus.DRAFT,
                null,
                now,
                now,
                null,
                null,
                null);

        CreditApplication saved = applications.save(application);
        history.append(new StatusHistory(
                null, saved.id(), null, ApplicationStatus.DRAFT, "created", null, account.email(), now));
        return saved;
    }
}
