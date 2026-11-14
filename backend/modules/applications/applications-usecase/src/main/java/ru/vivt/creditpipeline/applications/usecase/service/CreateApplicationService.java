package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.usecase.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.applications.usecase.port.in.CreateApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.ApplicationNumberGenerator;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.applications.usecase.validation.ApplicationRequestValidator;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.clients.api.error.ProfileRequiredException;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;
import ru.vivt.creditpipeline.sharedkernel.Money;

@Service
@Transactional
public class CreateApplicationService implements CreateApplicationUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ClientDirectory clients;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationNumberGenerator numbers;
    private final ApplicationRequestValidator validator;
    private final AuditRecorder audit;
    private final Clock clock;

    public CreateApplicationService(
            CurrentUserQuery currentUserQuery,
            ClientDirectory clients,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ApplicationNumberGenerator numbers,
            ApplicationRequestValidator validator,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.clients = clients;
        this.applications = applications;
        this.history = history;
        this.numbers = numbers;
        this.validator = validator;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public CreditApplication create(CreateApplicationCommand command) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        if (account.role() != Role.CLIENT) {
            throw new ForbiddenOperationException("Создавать заявки может только клиент");
        }

        Map<String, String> errors = validator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        ClientProfile client = clients.findByUserId(account.id()).orElseThrow(ProfileRequiredException::new);
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication application = new CreditApplication(
                null,
                numbers.next(),
                client.id(),
                Money.of(command.amount()),
                command.termMonths(),
                command.purpose().trim(),
                ApplicationStatus.DRAFT,
                null,
                null,
                null,
                null,
                now,
                now,
                null,
                null,
                null,
                null);

        CreditApplication saved = applications.save(application);
        history.append(new StatusHistory(
                null, saved.id(), null, ApplicationStatus.DRAFT, "created", null, account.id(), account.email(), now));
        audit.record(new AuditEntry(
                account.id(),
                AuditAction.CREATE,
                "CreditApplication",
                saved.id(),
                Map.of("number", saved.number(), "status", saved.status().name())));
        return saved;
    }
}
