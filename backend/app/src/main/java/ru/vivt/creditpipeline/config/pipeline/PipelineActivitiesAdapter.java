package ru.vivt.creditpipeline.config.pipeline;

import java.time.OffsetDateTime;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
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
 */
@Component("pipelineActivities")
public class PipelineActivitiesAdapter implements PipelineActivities {

    private final CheckDocumentPackage checkDocumentPackage;
    private final RunScoring runScoring;
    private final ApplyAutomaticDecision applyDecision;
    private final ResolveApproval resolveOffer;

    public PipelineActivitiesAdapter(
            CheckDocumentPackage checkDocumentPackage,
            RunScoring runScoring,
            ApplyAutomaticDecision applyDecision,
            ResolveApproval resolveOffer) {
        this.checkDocumentPackage = checkDocumentPackage;
        this.runScoring = runScoring;
        this.applyDecision = applyDecision;
        this.resolveOffer = resolveOffer;
    }

    @Override
    public DocumentCheckResult checkDocumentPackage(long applicationId) {
        return checkDocumentPackage.check(applicationId);
    }

    @Override
    public ScoringStepResult runScoring(long applicationId) {
        return runScoring.run(applicationId);
    }

    @Override
    public DecisionResult applyDecision(long applicationId) {
        return applyDecision.apply(applicationId);
    }

    @Override
    public OffsetDateTime approvalDeadline(long applicationId) {
        return resolveOffer.approvalDeadline(applicationId);
    }

    @Override
    public ApprovalState advanceApproval(long applicationId) {
        try {
            return resolveOffer.resolve(applicationId);
        } catch (OptimisticLockingFailureException conflict) {
            // Гонку с подписью или отказом уже разрешила версия строки: переход применила
            // другая транзакция. Это не технический сбой шага (иначе заявка ушла бы в
            // эскалацию), поэтому перечитываем актуальное состояние и повторяем разрешение
            // один раз — метод идемпотентен. Повторный конфликт отдаём политике ретраев.
            return resolveOffer.resolve(applicationId);
        }
    }
}
