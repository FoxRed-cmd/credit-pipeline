package ru.vivt.creditpipeline.config.pipeline;

import java.time.OffsetDateTime;
import java.util.function.Supplier;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.applications.api.port.ApplicationEscalation;
import ru.vivt.creditpipeline.applications.usecase.port.in.ResolveApproval;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.decision.api.port.ApplyAutomaticDecision;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.documents.usecase.port.in.CheckDocumentPackage;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;
import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;
import ru.vivt.creditpipeline.scoring.api.port.RunScoring;

/**
 * Адаптер Temporal-активностей к use case'ам бизнес-модулей. Живёт в composition root
 * приложения: модуль {@code pipeline} видит только {@code *.api} чужих модулей, поэтому
 * связывание с их сценариями делает {@code app}.
 *
 * <p>Конфликт версий здесь — не технический сбой шага, а проигранная гонка с ручным
 * действием (ADR 0018 §4): активность повторяется один раз, а use case в новой транзакции
 * перечитывает агрегат. Только повторный конфликт доходит до политики ретраев Temporal и
 * может закончиться эскалацией.
 */
@Component("pipelineActivities")
public class PipelineActivitiesAdapter implements PipelineActivities {

    private final CheckDocumentPackage checkDocumentPackage;
    private final RunScoring runScoring;
    private final ApplyAutomaticDecision applyDecision;
    private final ResolveApproval resolveOffer;
    private final ApplicationEscalation escalation;

    public PipelineActivitiesAdapter(
            CheckDocumentPackage checkDocumentPackage,
            RunScoring runScoring,
            ApplyAutomaticDecision applyDecision,
            ResolveApproval resolveOffer,
            ApplicationEscalation escalation) {
        this.checkDocumentPackage = checkDocumentPackage;
        this.runScoring = runScoring;
        this.applyDecision = applyDecision;
        this.resolveOffer = resolveOffer;
        this.escalation = escalation;
    }

    @Override
    public DocumentCheckResult checkDocumentPackage(long applicationId) {
        return retryOnOptimisticLock(() -> checkDocumentPackage.check(applicationId));
    }

    @Override
    public ScoringStepResult runScoring(long applicationId) {
        return retryOnOptimisticLock(() -> runScoring.run(applicationId));
    }

    @Override
    public DecisionResult applyDecision(long applicationId) {
        return retryOnOptimisticLock(() -> applyDecision.apply(applicationId));
    }

    @Override
    public OffsetDateTime approvalDeadline(long applicationId) {
        return retryOnOptimisticLock(() -> resolveOffer.approvalDeadline(applicationId));
    }

    @Override
    public ApprovalState advanceApproval(long applicationId) {
        return retryOnOptimisticLock(() -> resolveOffer.resolve(applicationId));
    }

    @Override
    public void escalate(long applicationId, String step) {
        retryOnOptimisticLock(() -> escalation.escalate(applicationId, step));
    }

    /**
     * Гонку уже разрешила версия строки: переход применила другая транзакция. Это не
     * технический сбой шага (иначе заявка ушла бы в эскалацию), поэтому перечитываем
     * актуальное состояние и повторяем вызов один раз — use case идемпотентен. Повторный
     * конфликт отдаём политике ретраев Temporal.
     */
    private static <T> T retryOnOptimisticLock(Supplier<T> step) {
        try {
            return step.get();
        } catch (OptimisticLockingFailureException conflict) {
            return step.get();
        }
    }

    private static void retryOnOptimisticLock(Runnable step) {
        try {
            step.run();
        } catch (OptimisticLockingFailureException conflict) {
            step.run();
        }
    }
}
