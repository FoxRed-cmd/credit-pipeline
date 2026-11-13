package ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow;

import io.temporal.activity.ActivityOptions;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;

/**
 * Конвейер заявки: проверка пакета, скоринг и кредитная политика. Воркфлоу не пишет
 * бизнес-состояние сам: активности вызывают use case'ы, а статус читается из PostgreSQL.
 * Сигналы лишь поднимают флаг и будят ожидание; повторная проверка читает актуальное
 * состояние из базы.
 *
 * <p>Экземпляр создаёт Temporal, поэтому конструктор по умолчанию обязателен, а поля не
 * должны быть {@code final}: состояние восстанавливается из истории выполнения.
 */
public class ApplicationWorkflowImpl implements ApplicationWorkflow {

    private static final Duration ACTIVITY_TIMEOUT = Duration.ofSeconds(30);

    private boolean documentsUploaded;
    private boolean officerDecision;

    @Override
    public ApplicationWorkflowOutcome run(ApplicationWorkflowInput input) {
        PipelineActivities activities = Workflow.newActivityStub(
                PipelineActivities.class,
                ActivityOptions.newBuilder()
                        .setStartToCloseTimeout(ACTIVITY_TIMEOUT)
                        .build());

        while (true) {
            waitForDocuments(activities, input.applicationId());

            activities.runScoring(input.applicationId());
            DecisionResult decision = activities.applyDecision(input.applicationId());

            while (decision == DecisionResult.UNDER_REVIEW) {
                Workflow.await(() -> officerDecision || documentsUploaded);
                if (documentsUploaded) {
                    // Специалист запросил документы: заявка ушла из UNDER_REVIEW в
                    // NEEDS_DOCUMENTS, а resubmit снова будит конвейер. Проверяем пакет заново.
                    documentsUploaded = false;
                    break;
                }
                officerDecision = false;
                decision = activities.applyDecision(input.applicationId());
            }

            if (decision != DecisionResult.UNDER_REVIEW) {
                return decision == DecisionResult.APPROVED
                        ? ApplicationWorkflowOutcome.APPROVED
                        : ApplicationWorkflowOutcome.REJECTED;
            }
        }
    }

    private DocumentCheckResult waitForDocuments(PipelineActivities activities, long applicationId) {
        DocumentCheckResult documents = activities.checkDocumentPackage(applicationId);
        while (documents == DocumentCheckResult.NEEDS_DOCUMENTS) {
            Workflow.await(() -> documentsUploaded);
            documentsUploaded = false;
            documents = activities.checkDocumentPackage(applicationId);
        }
        return documents;
    }

    @Override
    public void documentsUploaded() {
        documentsUploaded = true;
    }

    @Override
    public void officerDecision() {
        officerDecision = true;
    }
}
