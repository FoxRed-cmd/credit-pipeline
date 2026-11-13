package ru.vivt.creditpipeline.pipeline.usecase.port.out;

import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.usecase.model.PipelineExecution;

/**
 * Клиент Temporal, скрытый за портом: сценарий не знает ни про {@code WorkflowClient}, ни
 * про типы SDK. Реализация — в {@code pipeline-adapter-temporal}.
 */
public interface ApplicationWorkflowGateway {

    void start(String workflowId, ApplicationWorkflowInput input);

    void signal(String workflowId, String signalName);

    void signalWithStart(String workflowId, ApplicationWorkflowInput input, String signalName);

    PipelineExecution execution(String workflowId);
}
