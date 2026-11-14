package ru.vivt.creditpipeline.pipeline.adapter.temporal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
import java.time.OffsetDateTime;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow.ApplicationWorkflow;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow.ApplicationWorkflowImpl;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowIds;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;
import ru.vivt.creditpipeline.pipeline.api.workflow.PipelineTaskQueues;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;
import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;

/**
 * Идемпотентность отправителя: повторный старт не создаёт второй экземпляр, сигнал будит
 * ожидающий воркфлоу, а сигнал завершённому процессу считается доставленным.
 */
class TemporalCommandSenderTest {

    private TestWorkflowEnvironment testEnv;
    private PipelineActivities activities;
    private TemporalCommandSender sender;

    @BeforeEach
    void startEnvironment() {
        testEnv = TestWorkflowEnvironment.newInstance();
        // Mockito копирует @ActivityMethod на сгенерированный метод, а SDK разрешает
        // аннотацию только на исходном интерфейсе — мок создаётся без аннотаций.
        activities = mock(PipelineActivities.class, withSettings().withoutAnnotations());
        when(activities.runScoring(anyLong())).thenReturn(ScoringStepResult.CALCULATED);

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
        when(activities.checkDocumentPackage(11)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(11)).thenReturn(DecisionResult.APPROVED);

        sender.signalWithStart(new ApplicationWorkflowInput(11), WorkflowSignals.DOCUMENTS_UPLOADED);
        sender.signalWithStart(new ApplicationWorkflowInput(11), WorkflowSignals.DOCUMENTS_UPLOADED);

        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).checkDocumentPackage(11);
    }

    @Test
    void documentsUploadedWakesWorkflowWaitingForDocuments() throws Exception {
        when(activities.checkDocumentPackage(12))
                .thenReturn(DocumentCheckResult.NEEDS_DOCUMENTS, DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(12)).thenReturn(DecisionResult.REJECTED);

        ApplicationWorkflow workflow = testEnv.getWorkflowClient()
                .newWorkflowStub(
                        ApplicationWorkflow.class, ApplicationWorkflowOptions.of(ApplicationWorkflowIds.of(12)));
        WorkflowClient.start(workflow::run, new ApplicationWorkflowInput(12));
        testEnv.sleep(Duration.ofSeconds(1));
        verify(activities, never()).runScoring(12);

        sender.signalWithStart(new ApplicationWorkflowInput(12), WorkflowSignals.DOCUMENTS_UPLOADED);

        assertThat(outcome(12)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(2)).checkDocumentPackage(12);
        verify(activities, times(1)).runScoring(12);
    }

    @Test
    void signalToCompletedWorkflowIsTreatedAsDelivered() throws Exception {
        when(activities.checkDocumentPackage(13)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(13)).thenReturn(DecisionResult.APPROVED);
        when(activities.approvalDeadline(13)).thenReturn(OffsetDateTime.now().minusSeconds(1));
        when(activities.advanceApproval(13)).thenReturn(ApprovalState.EXPIRED);

        sender.signalWithStart(new ApplicationWorkflowInput(13), WorkflowSignals.DOCUMENTS_UPLOADED);
        assertThat(outcome(13)).isEqualTo(ApplicationWorkflowOutcome.EXPIRED);

        sender.signalWithStart(new ApplicationWorkflowInput(13), WorkflowSignals.SIGN);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).checkDocumentPackage(13);
    }

    @Test
    void documentsUploadedSignalIsVisibleInWorkflowHistory() {
        when(activities.checkDocumentPackage(14)).thenReturn(DocumentCheckResult.NEEDS_DOCUMENTS);
        when(activities.applyDecision(14)).thenReturn(DecisionResult.UNDER_REVIEW);

        ApplicationWorkflow workflow = testEnv.getWorkflowClient()
                .newWorkflowStub(
                        ApplicationWorkflow.class, ApplicationWorkflowOptions.of(ApplicationWorkflowIds.of(14)));
        WorkflowClient.start(workflow::run, new ApplicationWorkflowInput(14));
        testEnv.sleep(Duration.ofSeconds(1));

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
