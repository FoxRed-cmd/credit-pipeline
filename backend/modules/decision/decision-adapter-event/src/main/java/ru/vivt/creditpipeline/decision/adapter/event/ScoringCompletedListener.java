package ru.vivt.creditpipeline.decision.adapter.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.decision.usecase.port.in.ApplyAutomaticDecision;
import ru.vivt.creditpipeline.scoring.api.event.ScoringCompletedEvent;

/** После расчёта скоринга применяет правила и завершает этап решения в той же транзакции. */
@Component
public class ScoringCompletedListener {

    private final ApplyAutomaticDecision applyAutomaticDecision;

    public ScoringCompletedListener(ApplyAutomaticDecision applyAutomaticDecision) {
        this.applyAutomaticDecision = applyAutomaticDecision;
    }

    @EventListener
    public void onScoringCompleted(ScoringCompletedEvent event) {
        applyAutomaticDecision.apply(event.applicationId());
    }
}
