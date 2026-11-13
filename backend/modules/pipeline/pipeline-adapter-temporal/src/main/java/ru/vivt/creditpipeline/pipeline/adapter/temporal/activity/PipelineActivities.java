package ru.vivt.creditpipeline.pipeline.adapter.temporal.activity;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;

/**
 * Активности конвейера. Каждая возвращает состояние, а не факт выполнения: повтор после
 * коммита обязан вернуть тот же результат (ADR 0018). Реализация делегирует текущим
 * use case'ам бизнес-модулей; сами правила остаются там.
 */
@ActivityInterface
public interface PipelineActivities {

    @ActivityMethod(name = "checkDocumentPackage")
    DocumentCheckResult checkDocumentPackage(long applicationId);

    @ActivityMethod(name = "runScoring")
    ScoringStepResult runScoring(long applicationId);

    @ActivityMethod(name = "applyDecision")
    DecisionResult applyDecision(long applicationId);
}
