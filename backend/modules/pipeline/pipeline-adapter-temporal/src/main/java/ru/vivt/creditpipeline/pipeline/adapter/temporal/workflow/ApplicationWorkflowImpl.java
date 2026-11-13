package ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow;

import io.temporal.activity.ActivityOptions;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineDurations;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineSteps;

/**
 * Минимальный воркфлоу спайка: одна активность, один сигнал, один таймер. Он ничего не
 * пишет в PostgreSQL — статус заявки по-прежнему меняют use case'ы, а здесь проверяется
 * durable execution: сигнал будит ожидание, таймер истекает через 14 дней.
 *
 * <p>Экземпляр создаёт Temporal, поэтому конструктор по умолчанию обязателен, а поля не
 * должны быть {@code final}: состояние восстанавливается из истории выполнения.
 */
public class ApplicationWorkflowImpl implements ApplicationWorkflow {

    private static final Duration ACTIVITY_TIMEOUT = Duration.ofSeconds(30);

    private boolean signed;

    @Override
    public ApplicationWorkflowOutcome run(ApplicationWorkflowInput input) {
        PipelineActivities activities = Workflow.newActivityStub(
                PipelineActivities.class,
                ActivityOptions.newBuilder()
                        .setStartToCloseTimeout(ACTIVITY_TIMEOUT)
                        .build());

        activities.recordStep(input.applicationId(), PipelineSteps.STARTED);

        boolean signedInTime = Workflow.await(PipelineDurations.OFFER_VALIDITY, () -> signed);
        return signedInTime ? ApplicationWorkflowOutcome.SIGNED : ApplicationWorkflowOutcome.EXPIRED;
    }

    @Override
    public void documentsUploaded() {
        // Состояние заявки читается из PostgreSQL, сигнал лишь будит процесс. Повторную
        // проверку пакета сюда добавит тикет 23 вместе с активностями конвейера.
    }

    @Override
    public void sign() {
        signed = true;
    }
}
