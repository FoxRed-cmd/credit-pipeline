package ru.vivt.creditpipeline.scoring.usecase.service;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.decision.api.port.InterestRateTable;
import ru.vivt.creditpipeline.scoring.api.model.ScoringFactors;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;
import ru.vivt.creditpipeline.scoring.api.port.ScoringRunsView;
import ru.vivt.creditpipeline.scoring.usecase.port.out.ScoringRunRepository;

/** Последний расчёт заявки для соседних модулей; ставка выводится из балла по справочнику. */
@Service
@Transactional(readOnly = true)
public class ScoringRunsViewService implements ScoringRunsView {

    private final ScoringRunRepository scoringRuns;
    private final InterestRateTable interestRates;

    public ScoringRunsViewService(ScoringRunRepository scoringRuns, InterestRateTable interestRates) {
        this.scoringRuns = scoringRuns;
        this.interestRates = interestRates;
    }

    @Override
    public Optional<ScoringRunView> findLatest(long applicationId) {
        return scoringRuns
                .findLatest(applicationId)
                .map(run -> new ScoringRunView(
                        run.id(),
                        run.applicationId(),
                        run.score(),
                        run.pdn(),
                        run.monthlyPayment(),
                        interestRates.rateFor(run.score()),
                        new ScoringFactors(
                                run.factors().creditHistory(),
                                run.factors().income(),
                                run.factors().employment(),
                                run.factors().other()),
                        run.bureauSummary() != null
                                && Boolean.TRUE.equals(run.bureauSummary().get("currentDelinquency")),
                        run.recommendation(),
                        run.recommendationReason(),
                        run.createdAt(),
                        run.createdBy()));
    }
}
