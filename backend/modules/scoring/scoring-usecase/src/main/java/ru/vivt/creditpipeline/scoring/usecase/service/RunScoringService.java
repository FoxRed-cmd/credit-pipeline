package ru.vivt.creditpipeline.scoring.usecase.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.model.BorrowerProfileView;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.decision.api.port.InterestRateTable;
import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;
import ru.vivt.creditpipeline.scoring.domain.model.BureauReport;
import ru.vivt.creditpipeline.scoring.domain.model.EmploymentType;
import ru.vivt.creditpipeline.scoring.domain.model.IncomeConfirmation;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringProfile;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringResult;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringRun;
import ru.vivt.creditpipeline.scoring.domain.service.ScoringCalculator;
import ru.vivt.creditpipeline.scoring.api.port.RunScoring;
import ru.vivt.creditpipeline.scoring.usecase.port.out.CreditBureauClient;
import ru.vivt.creditpipeline.scoring.usecase.port.out.ScoringRunRepository;

/**
 * Считает балл и ПДН по анкете и ответу БКИ, сохраняет расчёт и обновляет снимок в заявке.
 * Вызывается активностью воркфлоу после перехода в {@code SCORING} (ADR 0018), а не
 * синхронным слушателем события.
 */
@Service
@Transactional
public class RunScoringService implements RunScoring {

    private static final String MODEL_VERSION = "v1";

    private final ApplicationScoringView applications;
    private final ClientDirectory clients;
    private final CreditBureauClient bureauClient;
    private final InterestRateTable interestRates;
    private final ScoringRunRepository scoringRuns;
    private final Clock clock;
    private final ScoringCalculator calculator = new ScoringCalculator();

    public RunScoringService(
            ApplicationScoringView applications,
            ClientDirectory clients,
            CreditBureauClient bureauClient,
            InterestRateTable interestRates,
            ScoringRunRepository scoringRuns,
            Clock clock) {
        this.applications = applications;
        this.clients = clients;
        this.bureauClient = bureauClient;
        this.interestRates = interestRates;
        this.scoringRuns = scoringRuns;
        this.clock = clock;
    }

    @Override
    public ScoringStepResult run(long applicationId) {
        ApplicationFacts application = applications.findById(applicationId).orElse(null);
        if (application == null || !"SCORING".equals(application.status())) {
            return ScoringStepResult.NOT_APPLICABLE;
        }
        if (alreadyCalculated(application)) {
            return ScoringStepResult.ALREADY_CALCULATED;
        }
        BorrowerProfileView profileView = applications
                .findBorrowerProfile(applicationId)
                .orElseThrow(
                        () -> new IllegalStateException("У заявки %d нет анкеты заёмщика".formatted(applicationId)));
        ClientProfile client = clients.findById(application.clientId())
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет клиента %d".formatted(applicationId, application.clientId())));

        LocalDate today = LocalDate.now(clock);
        BureauReport bureau = bureauClient.fetch(client.id());
        ScoringResult result = calculator.calculate(
                toScoringProfile(application, profileView, client), bureau, today, interestRates::rateFor);
        OffsetDateTime now = OffsetDateTime.now(clock);

        scoringRuns.save(new ScoringRun(
                null,
                applicationId,
                result.score(),
                result.pdn(),
                result.monthlyPayment(),
                result.factors(),
                bureauSummary(bureau),
                null,
                null,
                MODEL_VERSION,
                null,
                now));
        applications.recordScoring(
                applicationId, result.score(), result.pdn(), result.interestRate(), result.monthlyPayment(), now);
        return ScoringStepResult.CALCULATED;
    }

    /**
     * Заявка уже имеет снимок расчёта, и после него не было нового перехода в {@code SCORING}:
     * значит, предыдущая попытка активности закоммичена. Перезапуск из {@code UNDER_REVIEW}
     * обновляет {@code updatedAt} заявки позже последнего расчёта и снова считается.
     */
    private boolean alreadyCalculated(ApplicationFacts application) {
        if (application.currentScore() == null) {
            return false;
        }
        return scoringRuns
                .findLatest(application.id())
                .map(run -> !application.updatedAt().isAfter(run.createdAt()))
                .orElse(false);
    }

    private static ScoringProfile toScoringProfile(
            ApplicationFacts application, BorrowerProfileView profile, ClientProfile client) {
        return new ScoringProfile(
                application.amount(),
                application.termMonths(),
                profile.monthlyIncome(),
                IncomeConfirmation.valueOf(profile.incomeConfirmation()),
                EmploymentType.valueOf(profile.employmentType()),
                profile.employmentStartDate(),
                profile.existingMonthlyPayments(),
                client.birthDate());
    }

    private static Map<String, Object> bureauSummary(BureauReport bureau) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("overdueCount24Months", bureau.overdueCount24Months());
        summary.put("maxOverdueDays24Months", bureau.maxOverdueDays24Months());
        summary.put("currentDelinquency", bureau.currentDelinquency());
        summary.put("activeLoans", bureau.activeLoans());
        summary.put("inquiries6Months", bureau.inquiries6Months());
        summary.put("existingMonthlyPayments", bureau.existingMonthlyPayments());
        return summary;
    }
}
