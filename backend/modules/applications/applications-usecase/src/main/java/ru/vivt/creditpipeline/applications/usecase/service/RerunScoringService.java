package ru.vivt.creditpipeline.applications.usecase.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.port.OfficerReviewFlow;
import ru.vivt.creditpipeline.applications.usecase.port.in.RerunScoringUseCase;
import ru.vivt.creditpipeline.decision.api.event.OfficerDecisionAppliedEvent;
import ru.vivt.creditpipeline.decision.api.port.ApplyAutomaticDecision;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;
import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;
import ru.vivt.creditpipeline.scoring.api.port.RunScoring;
import ru.vivt.creditpipeline.scoring.api.port.ScoringRunsView;

/**
 * Пересчёт скоринга специалистом (спека 01 §3): заявка выходит из {@code UNDER_REVIEW} в
 * {@code SCORING}, считается новый балл, и правила снова применяются к последнему расчёту.
 * Так исключение либо возвращается в очередь с новой причиной, либо закрывается
 * автоматически; воркфлоу получает сигнал и перечитывает состояние.
 */
@Service
@Transactional
public class RerunScoringService implements RerunScoringUseCase {

    private final OfficerReviewFlow officerReview;
    private final RunScoring runScoring;
    private final ApplyAutomaticDecision applyDecision;
    private final ScoringRunsView scoringRuns;
    private final ApplicationEventPublisher events;

    public RerunScoringService(
            OfficerReviewFlow officerReview,
            RunScoring runScoring,
            ApplyAutomaticDecision applyDecision,
            ScoringRunsView scoringRuns,
            ApplicationEventPublisher events) {
        this.officerReview = officerReview;
        this.runScoring = runScoring;
        this.applyDecision = applyDecision;
        this.scoringRuns = scoringRuns;
        this.events = events;
    }

    @Override
    public ScoringRunView rerun(long applicationId) {
        officerReview.beginScoringRerun(applicationId);
        ScoringStepResult step = runScoring.run(applicationId);
        if (step != ScoringStepResult.CALCULATED) {
            throw new IllegalStateException(
                    "Пересчёт скоринга заявки %d не выполнен: %s".formatted(applicationId, step));
        }
        applyDecision.apply(applicationId);
        events.publishEvent(new OfficerDecisionAppliedEvent(applicationId));
        return scoringRuns
                .findLatest(applicationId)
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет расчёта после пересчёта".formatted(applicationId)));
    }
}
