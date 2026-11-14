package ru.vivt.creditpipeline.scoring.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.scoring.api.port.ScoringOutcomeRecorder;
import ru.vivt.creditpipeline.scoring.usecase.port.out.ScoringRunRepository;

/** Запись рекомендации кредитной политики к расчёту: делает модуль решений. */
@Service
@Transactional
public class ScoringOutcomeService implements ScoringOutcomeRecorder {

    private final ScoringRunRepository scoringRuns;

    public ScoringOutcomeService(ScoringRunRepository scoringRuns) {
        this.scoringRuns = scoringRuns;
    }

    @Override
    public void record(long scoringRunId, String recommendation, String reason) {
        scoringRuns.recordRecommendation(scoringRunId, recommendation, reason);
    }
}
