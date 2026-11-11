package ru.vivt.creditpipeline.core.application.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.core.application.command.UpsertBorrowerProfileCommand;
import ru.vivt.creditpipeline.core.application.port.in.UpsertBorrowerProfileUseCase;
import ru.vivt.creditpipeline.core.application.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.application.validation.BorrowerProfileRequestValidator;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.EmploymentType;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.Money;

@Service
@Transactional
public class UpsertBorrowerProfileService implements UpsertBorrowerProfileUseCase {

    private final CurrentUserService currentUserService;
    private final ApplicationAccessService access;
    private final BorrowerProfileRepository borrowerProfiles;
    private final BorrowerProfileRequestValidator validator;
    private final Clock clock;

    public UpsertBorrowerProfileService(
            CurrentUserService currentUserService,
            ApplicationAccessService access,
            BorrowerProfileRepository borrowerProfiles,
            BorrowerProfileRequestValidator validator,
            Clock clock) {
        this.currentUserService = currentUserService;
        this.access = access;
        this.borrowerProfiles = borrowerProfiles;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public BorrowerProfile upsert(long id, UpsertBorrowerProfileCommand command) {
        CurrentUser account = currentUserService.requireCurrentUser();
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
