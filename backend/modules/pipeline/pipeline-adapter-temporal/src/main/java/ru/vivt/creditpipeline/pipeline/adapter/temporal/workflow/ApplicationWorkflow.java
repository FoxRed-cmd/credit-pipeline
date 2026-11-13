package ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow;

import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;

/**
 * Entity Workflow заявки: один экземпляр на заявку от старта до терминального статуса.
 * Метод {@code run} завершается по сигналу подписи или по 14-дневному таймеру.
 */
@WorkflowInterface
public interface ApplicationWorkflow {

    @WorkflowMethod
    ApplicationWorkflowOutcome run(ApplicationWorkflowInput input);

    @SignalMethod(name = WorkflowSignals.DOCUMENTS_UPLOADED)
    void documentsUploaded();

    @SignalMethod(name = WorkflowSignals.SIGN)
    void sign();
}
