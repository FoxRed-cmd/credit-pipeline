package ru.vivt.creditpipeline.pipeline.adapter.temporal;

import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowStub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow.ApplicationWorkflow;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowIds;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.CommandSender;

/**
 * Отправляет команды outbox в Temporal через {@code signalWithStart}: отсутствующий
 * воркфлоу создаётся, запущенный — получает сигнал. Workflow ID фиксирован, политика
 * {@code REJECT_DUPLICATE}, поэтому повторная команда не создаёт второй экземпляр:
 * закрытый процесс уже не примет сигнал, и это считается успешной доставкой.
 */
@Component
public class TemporalCommandSender implements CommandSender {

    private static final Logger log = LoggerFactory.getLogger(TemporalCommandSender.class);

    private final WorkflowClient client;

    public TemporalCommandSender(WorkflowClient client) {
        this.client = client;
    }

    @Override
    public void signalWithStart(ApplicationWorkflowInput input, String signalName) {
        String workflowId = ApplicationWorkflowIds.of(input.applicationId());
        ApplicationWorkflow typed =
                client.newWorkflowStub(ApplicationWorkflow.class, ApplicationWorkflowOptions.of(workflowId));
        WorkflowStub stub = WorkflowStub.fromTyped(typed);
        try {
            stub.signalWithStart(signalName, new Object[0], new Object[] {input});
        } catch (WorkflowExecutionAlreadyStarted completed) {
            log.debug("Воркфлоу {} уже завершён, команда {} не требует действия", workflowId, signalName);
        }
    }
}
