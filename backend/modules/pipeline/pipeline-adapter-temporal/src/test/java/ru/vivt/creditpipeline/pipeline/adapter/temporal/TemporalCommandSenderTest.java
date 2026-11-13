package ru.vivt.creditpipeline.pipeline.adapter.temporal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import io.temporal.api.enums.v1.EventType;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowStub;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow.ApplicationWorkflow;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow.ApplicationWorkflowImpl;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowIds;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineSteps;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineTaskQueues;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;

/**
 * Идемпотентность отправителя: повторный старт не создаёт второй экземпляр, повторный
 * сигнал не ломает завершённый процесс, отсутствующий воркфлоу поднимается сигналом.
 */
class TemporalCommandSenderTest {

    private TestWorkflowEnvironment testEnv;
    private PipelineActivities activities;
    private TemporalCommandSender sender;

    @BeforeEach
    void startEnvironment() {
        testEnv = TestWorkflowEnvironment.newInstance();
        // Mockito копирует @ActivityMethod на метод мока, а SDK разрешает аннотацию только
        // на исходном интерфейсе — мок создаётся без аннотаций.
        activities = mock(PipelineActivities.class, withSettings().withoutAnnotations());
        when(activities.recordStep(anyLong(), anyString())).thenAnswer(invocation -> "ok");

        Worker worker = testEnv.newWorker(PipelineTaskQueues.APPLICATION);
        worker.registerWorkflowImplementationTypes(ApplicationWorkflowImpl.class);
        worker.registerActivitiesImplementations(activities);
        testEnv.start();

        sender = new TemporalCommandSender(testEnv.getWorkflowClient());
    }

    @AfterEach
    void stopEnvironment() {
        testEnv.close();
    }

    @Test
    void repeatedStartDoesNotCreateSecondInstance() {
        sender.signalWithStart(new ApplicationWorkflowInput(11), WorkflowSignals.DOCUMENTS_UPLOADED);
        sender.signalWithStart(new ApplicationWorkflowInput(11), WorkflowSignals.DOCUMENTS_UPLOADED);

        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).recordStep(11, PipelineSteps.STARTED);
        assertThat(testEnv.getWorkflowClient()
                        .newUntypedWorkflowStub(ApplicationWorkflowIds.of(11))
                        .describe()
                        .getStatus()
                        .name())
                .isEqualTo("WORKFLOW_EXECUTION_STATUS_RUNNING");
    }

    @Test
    void signalStartsAbsentWorkflowAndRepeatedSignalIsNoOp() throws Exception {
        sender.signalWithStart(new ApplicationWorkflowInput(12), WorkflowSignals.SIGN);
        testEnv.sleep(Duration.ofSeconds(1));

        assertThat(outcome(12)).isEqualTo(ApplicationWorkflowOutcome.SIGNED);

        sender.signalWithStart(new ApplicationWorkflowInput(12), WorkflowSignals.SIGN);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).recordStep(12, PipelineSteps.STARTED);
    }

    @Test
    void startFollowedBySignalCompletesRunningWorkflow() throws Exception {
        sender.signalWithStart(new ApplicationWorkflowInput(13), WorkflowSignals.DOCUMENTS_UPLOADED);
        testEnv.sleep(Duration.ofSeconds(1));

        sender.signalWithStart(new ApplicationWorkflowInput(13), WorkflowSignals.SIGN);
        testEnv.sleep(Duration.ofSeconds(1));

        assertThat(outcome(13)).isEqualTo(ApplicationWorkflowOutcome.SIGNED);
        verify(activities, times(1)).recordStep(13, PipelineSteps.STARTED);
    }

    @Test
    void documentsUploadedSignalIsDeliveredToTheWorkflow() {
        sender.signalWithStart(new ApplicationWorkflowInput(14), WorkflowSignals.DOCUMENTS_UPLOADED);
        testEnv.sleep(Duration.ofSeconds(1));

        boolean signaled =
                testEnv
                        .getWorkflowClient()
                        .fetchHistory(ApplicationWorkflowIds.of(14))
                        .getHistory()
                        .getEventsList()
                        .stream()
                        .filter(event -> event.getEventType() == EventType.EVENT_TYPE_WORKFLOW_EXECUTION_SIGNALED)
                        .anyMatch(event -> WorkflowSignals.DOCUMENTS_UPLOADED.equals(
                                event.getWorkflowExecutionSignaledEventAttributes()
                                        .getSignalName()));

        assertThat(signaled).isTrue();
    }

    private ApplicationWorkflowOutcome outcome(long applicationId) throws Exception {
        WorkflowClient client = testEnv.getWorkflowClient();
        ApplicationWorkflow workflow =
                client.newWorkflowStub(ApplicationWorkflow.class, ApplicationWorkflowIds.of(applicationId));
        return WorkflowStub.fromTyped(workflow).getResult(10, TimeUnit.SECONDS, ApplicationWorkflowOutcome.class);
    }
}
