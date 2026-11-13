package ru.vivt.creditpipeline.pipeline.usecase.service;

import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowIds;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;
import ru.vivt.creditpipeline.pipeline.usecase.port.in.ManageApplicationPipeline;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.ApplicationWorkflowGateway;
import ru.vivt.creditpipeline.pipeline.usecase.result.PipelineExecution;

/**
 * Переводит команды «старт/сигнал/состояние» в вызовы клиента Temporal с фиксированным
 * Workflow ID. Спайк вызывает сервис напрямую из REST-потока; тикет 22 заменит прямой
 * вызов записью в {@code pipeline.workflow_commands}.
 */
@Service
public class ApplicationPipelineService implements ManageApplicationPipeline {

    private final ApplicationWorkflowGateway workflows;

    public ApplicationPipelineService(ApplicationWorkflowGateway workflows) {
        this.workflows = workflows;
    }

    @Override
    public String start(long applicationId) {
        workflows.start(new ApplicationWorkflowInput(applicationId));
        return ApplicationWorkflowIds.of(applicationId);
    }

    @Override
    public String signalWithStart(long applicationId) {
        workflows.signalWithStart(new ApplicationWorkflowInput(applicationId), WorkflowSignals.SIGN);
        return ApplicationWorkflowIds.of(applicationId);
    }

    @Override
    public void sign(long applicationId) {
        workflows.signal(ApplicationWorkflowIds.of(applicationId), WorkflowSignals.SIGN);
    }

    @Override
    public PipelineExecution execution(long applicationId) {
        return workflows.execution(ApplicationWorkflowIds.of(applicationId));
    }
}
