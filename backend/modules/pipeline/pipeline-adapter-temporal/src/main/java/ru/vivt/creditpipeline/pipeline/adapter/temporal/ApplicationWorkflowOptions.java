package ru.vivt.creditpipeline.pipeline.adapter.temporal;

import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowOptions;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineTaskQueues;

/**
 * Единые параметры экземпляра воркфлоу заявки: одна очередь, фиксированный ID и запрет
 * второго экземпляра. Так клиент команд и smoke-клиент не расходятся в настройках.
 */
final class ApplicationWorkflowOptions {

    private ApplicationWorkflowOptions() {}

    static WorkflowOptions of(String workflowId) {
        return WorkflowOptions.newBuilder()
                .setTaskQueue(PipelineTaskQueues.APPLICATION)
                .setWorkflowId(workflowId)
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
                .build();
    }
}
