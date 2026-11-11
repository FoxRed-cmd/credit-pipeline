package ru.vivt.creditpipeline.applications.usecase.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.EmploymentType;
import ru.vivt.creditpipeline.applications.usecase.command.UpsertBorrowerProfileCommand;
import ru.vivt.creditpipeline.applications.usecase.port.in.UpsertBorrowerProfileUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.applications.usecase.validation.BorrowerProfileRequestValidator;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.Money;

@Service
@Transactional
public class UpsertBorrowerProfileService implements UpsertBorrowerProfileUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final BorrowerProfileRepository borrowerProfiles;
    private final BorrowerProfileRequestValidator validator;
    private final Clock clock;

    public UpsertBorrowerProfileService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            BorrowerProfileRepository borrowerProfiles,
            BorrowerProfileRequestValidator validator,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.borrowerProfiles = borrowerProfiles;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public BorrowerProfile upsert(long id, UpsertBorrowerProfileCommand command) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireOwned(id, account);
        if (application.status() != ApplicationStatus.DRAFT) {
            throw new InvalidStatusTransitionException("Анкету можно заполнить только в черновике заявки");
        }

        Map<String, String> errors = validator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        boolean unemployed = command.employmentType() == EmploymentType.UNEMPLOYED;
        BigDecimal monthlyIncome = Money.of(command.monthlyIncome());
        LocalDate employmentStartDate = unemployed ? null : command.employmentStartDate();
        BigDecimal existingPayments = Money.of(command.existingMonthlyPayments());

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
}
