package ru.vivt.creditpipeline.pipeline.adapter.temporal;

import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.BatchRequest;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowNotFoundException;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow.ApplicationWorkflow;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowIds;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineTaskQueues;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.ApplicationWorkflowGateway;
import ru.vivt.creditpipeline.pipeline.usecase.result.PipelineExecution;

/**
 * Клиент Temporal, реализующий порт сценария. Workflow ID выводится из заявки и фиксирован,
 * а политика {@code REJECT_DUPLICATE} не даёт создать второй экземпляр (ADR 0018). Проверка
 * результата ждёт секунду: smoke-эндпоинт не должен висеть на четырнадцатидневном таймере.
 */
@Component
public class TemporalWorkflowGateway implements ApplicationWorkflowGateway {

    private static final long RESULT_WAIT_SECONDS = 1;

    private final WorkflowClient client;

    public TemporalWorkflowGateway(WorkflowClient client) {
        this.client = client;
    }

    @Override
    public void start(ApplicationWorkflowInput input) {
        String workflowId = ApplicationWorkflowIds.of(input.applicationId());
        ApplicationWorkflow workflow = client.newWorkflowStub(ApplicationWorkflow.class, options(workflowId));
        WorkflowClient.start(workflow::run, input);
    }

    @Override
    public void signal(String workflowId, String signalName) {
        client.newUntypedWorkflowStub(workflowId).signal(signalName);
    }

    @Override
    public void signalWithStart(ApplicationWorkflowInput input, String signalName) {
        if (!WorkflowSignals.SIGN.equals(signalName)) {
            throw new IllegalArgumentException("Спайк знает только сигнал " + WorkflowSignals.SIGN);
        }
        String workflowId = ApplicationWorkflowIds.of(input.applicationId());
        ApplicationWorkflow workflow = client.newWorkflowStub(ApplicationWorkflow.class, options(workflowId));
        BatchRequest request = client.newSignalWithStartRequest();
        request.add(workflow::run, input);
        request.add(workflow::sign);
        client.signalWithStart(request);
    }

    @Override
    public PipelineExecution execution(String workflowId) {
        WorkflowStub stub = client.newUntypedWorkflowStub(workflowId);
        try {
            ApplicationWorkflowOutcome outcome =
                    stub.getResult(RESULT_WAIT_SECONDS, TimeUnit.SECONDS, ApplicationWorkflowOutcome.class);
            return PipelineExecution.completed(outcome);
        } catch (WorkflowNotFoundException absent) {
            return PipelineExecution.notFound();
        } catch (TimeoutException stillRunning) {
            return PipelineExecution.running();
        }
    }

    private WorkflowOptions options(String workflowId) {
        return WorkflowOptions.newBuilder()
                .setTaskQueue(PipelineTaskQueues.APPLICATION)
                .setWorkflowId(workflowId)
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
                .build();
    }
}
