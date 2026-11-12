package ru.vivt.creditpipeline.scoring.adapter.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.event.ScoringRequestedEvent;
import ru.vivt.creditpipeline.scoring.usecase.port.in.RunScoring;

/** Продолжает конвейер после проверки документов: считает скоринг в той же транзакции. */
@Component
public class ScoringRequestedListener {

    private final RunScoring runScoring;

    public ScoringRequestedListener(RunScoring runScoring) {
        this.runScoring = runScoring;
    }

    @EventListener
    public void onScoringRequested(ScoringRequestedEvent event) {
        runScoring.run(event.applicationId());
    }
}
