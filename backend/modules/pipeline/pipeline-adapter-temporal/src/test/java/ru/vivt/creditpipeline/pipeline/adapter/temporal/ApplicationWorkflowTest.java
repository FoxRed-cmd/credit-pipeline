package ru.vivt.creditpipeline.pipeline.adapter.temporal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowOptions;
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
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineDurations;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineSteps;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineTaskQueues;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;

/**
 * Спайк-проверки воркфлоу на {@link TestWorkflowEnvironment}: сигнал, таймер на 14 дней с
 * time-skipping, повторный старт и signalWithStart. Сервер в тесте — in-memory, поэтому
 * 14 дней проматываются за миллисекунды (ADR 0018).
 */
class ApplicationWorkflowTest {

    private TestWorkflowEnvironment testEnv;
    private PipelineActivities activities;

    @BeforeEach
    void startEnvironment() {
        testEnv = TestWorkflowEnvironment.newInstance();
        // Mockito копирует @ActivityMethod на сгенерированный метод, а SDK разрешает
        // аннотацию только на исходном интерфейсе — мок создаётся без аннотаций.
        activities = mock(PipelineActivities.class, withSettings().withoutAnnotations());
        when(activities.recordStep(anyLong(), anyString())).thenAnswer(invocation -> "ok");

        Worker worker = testEnv.newWorker(PipelineTaskQueues.APPLICATION);
        worker.registerWorkflowImplementationTypes(ApplicationWorkflowImpl.class);
        worker.registerActivitiesImplementations(activities);
        testEnv.start();
    }

    @AfterEach
    void stopEnvironment() {
        testEnv.close();
    }

    @Test
    void signalCompletesWorkflowBeforeTimer() throws Exception {
        ApplicationWorkflow workflow = start(1);

        workflow.sign();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.SIGNED);
        verify(activities).recordStep(1, PipelineSteps.STARTED);
    }

    @Test
    void timerExpiresOfferAfterFourteenDaysWithoutWaiting() throws Exception {
        ApplicationWorkflow workflow = start(2);

        testEnv.sleep(PipelineDurations.OFFER_VALIDITY.plusSeconds(1));

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.EXPIRED);
        verify(activities).recordStep(2, PipelineSteps.STARTED);
    }

    @Test
    void repeatedStartDoesNotCreateSecondInstance() {
        start(3);

        ApplicationWorkflow duplicate = client().newWorkflowStub(ApplicationWorkflow.class, options(3));

        assertThatThrownBy(() -> WorkflowClient.start(duplicate::run, new ApplicationWorkflowInput(3)))
                .isInstanceOf(WorkflowExecutionAlreadyStarted.class);

        testEnv.sleep(Duration.ofSeconds(1));
        verify(activities, times(1)).recordStep(3, PipelineSteps.STARTED);
    }

    @Test
    void signalWithStartStartsWorkflowWhenItIsAbsent() throws Exception {
        TemporalWorkflowGateway gateway = new TemporalWorkflowGateway(client());
        String workflowId = ApplicationWorkflowIds.of(4);

        gateway.signalWithStart(new ApplicationWorkflowInput(4), WorkflowSignals.SIGN);
        testEnv.sleep(Duration.ofSeconds(1));

        assertThat(gateway.execution(workflowId).outcome()).isEqualTo(ApplicationWorkflowOutcome.SIGNED);
        verify(activities, times(1)).recordStep(4, PipelineSteps.STARTED);
    }

    @Test
    void signalWithStartSignalsRunningWorkflowWithoutStartingAnother() throws Exception {
        TemporalWorkflowGateway gateway = new TemporalWorkflowGateway(client());
        String workflowId = ApplicationWorkflowIds.of(5);
        gateway.start(new ApplicationWorkflowInput(5));
        testEnv.sleep(Duration.ofSeconds(1));

        gateway.signalWithStart(new ApplicationWorkflowInput(5), WorkflowSignals.SIGN);
        testEnv.sleep(Duration.ofSeconds(1));

        assertThat(gateway.execution(workflowId).outcome()).isEqualTo(ApplicationWorkflowOutcome.SIGNED);
        verify(activities, times(1)).recordStep(5, PipelineSteps.STARTED);
    }

    private ApplicationWorkflow start(long applicationId) {
        ApplicationWorkflow workflow = client().newWorkflowStub(ApplicationWorkflow.class, options(applicationId));
        WorkflowClient.start(workflow::run, new ApplicationWorkflowInput(applicationId));
        return workflow;
    }

    private ApplicationWorkflowOutcome result(ApplicationWorkflow workflow) throws Exception {
        return WorkflowStub.fromTyped(workflow).getResult(10, TimeUnit.SECONDS, ApplicationWorkflowOutcome.class);
    }

    private WorkflowClient client() {
        return testEnv.getWorkflowClient();
    }

    private static WorkflowOptions options(long applicationId) {
        return WorkflowOptions.newBuilder()
                .setTaskQueue(PipelineTaskQueues.APPLICATION)
                .setWorkflowId(ApplicationWorkflowIds.of(applicationId))
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
                .build();
    }
}
