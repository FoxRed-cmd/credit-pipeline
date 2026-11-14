package ru.vivt.creditpipeline.pipeline.adapter.temporal.activity;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.applications.api.model.EscalationOutcome;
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

    /** Срок действия одобрения; {@code null}, если заявка уже не в {@code APPROVED}. */
    @ActivityMethod(name = "approvalDeadline")
    OffsetDateTime approvalDeadline(long applicationId);

    /**
     * Применяет подпись, отказ или истечение по текущему статусу и возвращает состояние
     * предложения; повторный вызов безопасен.
     */
    @ActivityMethod(name = "advanceApproval")
    ApprovalState advanceApproval(long applicationId);

    /**
     * Системный переход {@code ESCALATE} после исчерпания попыток шага: заявка уходит в
     * {@code UNDER_REVIEW}, а причина (код шага) пишется в историю и аудит. Повтор после
     * коммита идемпотентен и возвращает {@code ALREADY_ESCALATED}; статус вне шагов
     * конвейера — {@code NOT_APPLICABLE}, а не ошибка.
     */
    @ActivityMethod(name = "escalate")
    EscalationOutcome escalate(long applicationId, String step);
}
