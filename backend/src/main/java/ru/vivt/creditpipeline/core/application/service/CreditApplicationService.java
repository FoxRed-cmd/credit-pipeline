package ru.vivt.creditpipeline.core.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.core.application.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.core.application.command.UpdateApplicationCommand;
import ru.vivt.creditpipeline.core.application.command.UpsertBorrowerProfileCommand;
import ru.vivt.creditpipeline.core.application.port.in.CreditApplicationUseCase;
import ru.vivt.creditpipeline.core.application.port.in.MeUseCase;
import ru.vivt.creditpipeline.core.application.port.out.ApplicationNumberGenerator;
import ru.vivt.creditpipeline.core.application.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.core.application.port.out.ClientRepository;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.core.application.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.core.application.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.core.application.query.SortOrder;
import ru.vivt.creditpipeline.core.application.result.ApplicationCard;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.application.validation.ApplicationRequestValidator;
import ru.vivt.creditpipeline.core.application.validation.BorrowerProfileRequestValidator;
import ru.vivt.creditpipeline.core.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.Client;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.EmploymentType;
import ru.vivt.creditpipeline.core.domain.model.Role;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;
import ru.vivt.creditpipeline.core.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.core.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.core.error.BorrowerProfileRequiredException;
import ru.vivt.creditpipeline.core.error.FieldValidationException;
import ru.vivt.creditpipeline.core.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.core.error.ProfileRequiredException;

@Service
@Transactional
public class CreditApplicationService implements CreditApplicationUseCase {

    private static final int MAX_PAGE_SIZE = 100;
    private static final List<ApplicationStatus> EXCEPTIONS =
            List.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_DOCUMENTS);

    private final MeUseCase meUseCase;
    private final ClientRepository clients;
    private final CreditApplicationRepository applications;
    private final BorrowerProfileRepository borrowerProfiles;
    private final StatusHistoryRepository history;
    private final ApplicationNumberGenerator numbers;
    private final ApplicationRequestValidator validator;
    private final BorrowerProfileRequestValidator borrowerProfileValidator;
    private final Clock clock;

    public CreditApplicationService(
            MeUseCase meUseCase,
            ClientRepository clients,
            CreditApplicationRepository applications,
            BorrowerProfileRepository borrowerProfiles,
            StatusHistoryRepository history,
            ApplicationNumberGenerator numbers,
            ApplicationRequestValidator validator,
            BorrowerProfileRequestValidator borrowerProfileValidator,
            Clock clock) {
        this.meUseCase = meUseCase;
        this.clients = clients;
        this.applications = applications;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
        this.numbers = numbers;
        this.validator = validator;
        this.borrowerProfileValidator = borrowerProfileValidator;
        this.clock = clock;
    }

    @Override
    public CreditApplication create(CreateApplicationCommand command) {
        CurrentUser account = meUseCase.requireCurrentUser();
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
                money(command.amount()),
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
        writeHistory(saved.id(), null, ApplicationStatus.DRAFT, "created", null, account, now);
        return saved;
    }

    @Override
    public ApplicationPage list(ListApplicationsQuery query) {
        CurrentUser account = meUseCase.requireCurrentUser();
        int safePage = Math.max(query.page(), 0);
        int safeSize = Math.min(Math.max(query.size(), 1), MAX_PAGE_SIZE);
        SortOrder sort = parseSort(query.sort());

        ApplicationSearchCriteria criteria = new ApplicationSearchCriteria(
                account.id(),
                account.role() == Role.CLIENT,
                account.role() != Role.CLIENT,
                account.role() == Role.OFFICER && !"all".equalsIgnoreCase(query.scope()),
                query.status(),
                safePage,
                safeSize,
                sort.property(),
                sort.ascending());
        return applications.find(criteria);
    }

    @Override
    public ApplicationCard get(long id) {
        CurrentUser account = meUseCase.requireCurrentUser();
        CreditApplication application = requireVisible(id, account);
        BorrowerProfile profile = borrowerProfiles.findByApplicationId(id).orElse(null);
        List<StatusHistory> changes = history.findByApplicationId(id);
        return new ApplicationCard(
                application, profile, changes, allowedOperations(application, account.role(), profile != null));
    }

    @Override
    public CreditApplication update(long id, UpdateApplicationCommand command) {
        CurrentUser account = meUseCase.requireCurrentUser();
        CreditApplication application = requireOwned(id, account);
        if (application.status() != ApplicationStatus.DRAFT) {
            throw new InvalidStatusTransitionException("Редактировать можно только черновик заявки");
        }

        Map<String, String> errors = validator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        return applications.save(application.withTerms(
                money(command.amount()),
                command.termMonths(),
                command.purpose().trim(),
                OffsetDateTime.now(clock)));
    }

    @Override
    public BorrowerProfile upsertBorrowerProfile(long id, UpsertBorrowerProfileCommand command) {
        CurrentUser account = meUseCase.requireCurrentUser();
        CreditApplication application = requireOwned(id, account);
        if (application.status() != ApplicationStatus.DRAFT) {
            throw new InvalidStatusTransitionException("Анкету можно заполнить только в черновике заявки");
        }

        Map<String, String> errors = borrowerProfileValidator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        boolean unemployed = command.employmentType() == EmploymentType.UNEMPLOYED;
        BigDecimal monthlyIncome = money(command.monthlyIncome());
        LocalDate employmentStartDate = unemployed ? null : command.employmentStartDate();
        BigDecimal existingPayments = money(command.existingMonthlyPayments());

        BorrowerProfile profile = borrowerProfiles
                .findByApplicationId(id)
                .map(existing -> existing.withDetails(
                        monthlyIncome,
                        command.incomeConfirmation(),
                        command.employmentType(),
                        employmentStartDate,
                        existingPayments))
                .orElseGet(() -> new BorrowerProfile(
                        null,
                        id,
                        monthlyIncome,
                        command.incomeConfirmation(),
                        command.employmentType(),
                        employmentStartDate,
                        existingPayments,
                        OffsetDateTime.now(clock)));
        return borrowerProfiles.save(profile);
    }

    @Override
    public CreditApplication submit(long id) {
        CurrentUser account = meUseCase.requireCurrentUser();
        CreditApplication application = requireOwned(id, account);

        ApplicationStatus from = application.status();
        ApplicationStatus target = ApplicationTransitions.byUser(from, ApplicationEvent.SUBMIT, account.role());

        if (clients.findByUserId(account.id()).isEmpty()) {
            throw new ProfileRequiredException();
        }
        if (borrowerProfiles.findByApplicationId(id).isEmpty()) {
            throw new BorrowerProfileRequiredException();
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = applications.save(application.withStatus(target, now));
        writeHistory(saved.id(), from, target, ApplicationEvent.SUBMIT.code(), null, account, now);
        return saved;
    }

    private List<String> allowedOperations(CreditApplication application, Role role, boolean hasBorrowerProfile) {
        if (role != Role.CLIENT || application.status() != ApplicationStatus.DRAFT) {
            return List.of();
        }
        List<String> operations = new ArrayList<>();
        operations.add("editProfile");
        if (hasBorrowerProfile) {
            operations.add("submit");
        }
        return List.copyOf(operations);
    }

    private CreditApplication requireVisible(long id, CurrentUser account) {
        CreditApplication application = applications.findById(id).orElseThrow(ApplicationNotFoundException::new);
        if (account.role() == Role.CLIENT) {
            if (!owns(application, account)) {
                throw new ApplicationNotFoundException();
            }
        } else if (application.status() == ApplicationStatus.DRAFT) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    private CreditApplication requireOwned(long id, CurrentUser account) {
        CreditApplication application = applications.findById(id).orElseThrow(ApplicationNotFoundException::new);
        if (!owns(application, account)) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    private static boolean owns(CreditApplication application, CurrentUser account) {
        return application.client().user().id().equals(account.id());
    }

    private void writeHistory(
            Long applicationId,
            ApplicationStatus from,
            ApplicationStatus to,
            String event,
            String comment,
            CurrentUser account,
            OffsetDateTime now) {
        history.append(new StatusHistory(null, applicationId, from, to, event, comment, account.email(), now));
    }

    private static SortOrder parseSort(String sort) {
        String[] parts = sort == null ? new String[0] : sort.split(",");
        String property = parts.length == 0 ? "createdAt" : parts[0].trim();
        property = switch (property) {
            case "createdAt", "updatedAt", "decidedAt", "amount", "status", "number" -> property;
            default -> "createdAt";
        };
        boolean ascending = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        return new SortOrder(property, ascending);
    }

    private static BigDecimal money(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
