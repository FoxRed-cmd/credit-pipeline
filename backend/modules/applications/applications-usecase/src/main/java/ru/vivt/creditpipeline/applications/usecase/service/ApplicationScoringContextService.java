package ru.vivt.creditpipeline.applications.usecase.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.model.BorrowerProfileView;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;

/**
 * Данные заявки для скоринга и снимок последнего расчёта. Все методы вызываются в
 * транзакции конвейера, начатой модулем заявок.
 */
@Service
@Transactional
public class ApplicationScoringContextService implements ApplicationScoringView {

    private final CreditApplicationRepository applications;
    private final BorrowerProfileRepository borrowerProfiles;

    public ApplicationScoringContextService(
            CreditApplicationRepository applications, BorrowerProfileRepository borrowerProfiles) {
        this.applications = applications;
        this.borrowerProfiles = borrowerProfiles;
    }

    @Override
    public Optional<ApplicationFacts> findById(long applicationId) {
        return applications.findById(applicationId).map(ApplicationScoringContextService::toFacts);
    }

    @Override
    public Optional<BorrowerProfileView> findBorrowerProfile(long applicationId) {
        return borrowerProfiles.findByApplicationId(applicationId).map(ApplicationScoringContextService::toView);
    }

    @Override
    public boolean isKnownClient(long clientId, OffsetDateTime notBefore) {
        return applications.hasIssuedSince(clientId, notBefore) && !applications.hasRejectedSince(clientId, notBefore);
    }

    @Override
    public void recordScoring(
            long applicationId,
            int score,
            BigDecimal pdn,
            BigDecimal interestRate,
            BigDecimal monthlyPayment,
            OffsetDateTime calculatedAt) {
        CreditApplication application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        applications.save(application.withScoring(score, pdn, interestRate, monthlyPayment, calculatedAt));
    }

    private static ApplicationFacts toFacts(CreditApplication application) {
        return new ApplicationFacts(
                application.id(),
                application.clientId(),
                application.amount(),
                application.termMonths(),
                application.status().name(),
                application.currentScore(),
                application.updatedAt());
    }

    private static BorrowerProfileView toView(BorrowerProfile profile) {
        return new BorrowerProfileView(
                profile.monthlyIncome(),
                profile.incomeConfirmation().name(),
                profile.employmentType().name(),
                profile.employmentStartDate(),
                profile.existingMonthlyPayments());
    }
}
