package ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow;

import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;

/**
 * Entity Workflow заявки: один экземпляр на заявку от старта до терминального статуса.
 * Воркфлоу ведёт заявку через проверку пакета, скоринг и кредитную политику; после
 * одобрения ждёт подписи, отказа или истечения срока и выполняет выдачу.
 */
@WorkflowInterface
public interface ApplicationWorkflow {

    @WorkflowMethod
    ApplicationWorkflowOutcome run(ApplicationWorkflowInput input);

    @SignalMethod(name = WorkflowSignals.DOCUMENTS_UPLOADED)
    void documentsUploaded();

    @SignalMethod(name = WorkflowSignals.OFFICER_DECISION)
    void officerDecision();

    @SignalMethod(name = WorkflowSignals.SIGN)
    void signed();

    @SignalMethod(name = WorkflowSignals.DECLINE)
    void declined();

    @SignalMethod(name = WorkflowSignals.ISSUE_MANUALLY)
    void issuedManually();
}
