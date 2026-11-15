package ru.vivt.creditpipeline.pipeline.adapter.temporal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import io.temporal.api.enums.v1.WorkflowExecutionStatus;
import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.applications.api.model.EscalationOutcome;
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
 * Воркфлоу заявки на {@link TestWorkflowEnvironment}: проверка пакета, скоринг, решение и
 * ожидание подписи или истечения одобрения. Сервер in-memory, поэтому сигналы и таймеры
 * доставляются без реальных задержек.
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
        when(activities.runScoring(anyLong())).thenReturn(ScoringStepResult.CALCULATED);
        when(activities.escalate(anyLong(), anyString())).thenReturn(EscalationOutcome.ESCALATED);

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
    void approvedApplicationWaitsForSignatureAndThenIssues() throws Exception {
        when(activities.checkDocumentPackage(1)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(1)).thenReturn(DecisionResult.APPROVED);
        when(activities.approvalDeadline(1)).thenReturn(OffsetDateTime.now().plusDays(14));
        when(activities.advanceApproval(1)).thenReturn(ApprovalState.ISSUED);

        ApplicationWorkflow workflow = start(1);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, never()).advanceApproval(1);
        workflow.signed();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.ISSUED);
        verify(activities).advanceApproval(1);
    }

    @Test
    void missingDocumentsWaitForSignalAndThenContinue() throws Exception {
        when(activities.checkDocumentPackage(2))
                .thenReturn(DocumentCheckResult.NEEDS_DOCUMENTS, DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(2)).thenReturn(DecisionResult.REJECTED);

        ApplicationWorkflow workflow = start(2);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).checkDocumentPackage(2);
        verify(activities, never()).runScoring(2);

        workflow.documentsUploaded();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(2)).checkDocumentPackage(2);
        verify(activities).runScoring(2);
        verify(activities).applyDecision(2);
    }

    @Test
    void manualReviewWaitsForOfficerDecisionSignal() throws Exception {
        when(activities.checkDocumentPackage(3)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(3)).thenReturn(DecisionResult.UNDER_REVIEW, DecisionResult.REJECTED);

        ApplicationWorkflow workflow = start(3);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).applyDecision(3);

        workflow.officerDecision();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(2)).applyDecision(3);
    }

    @Test
    void documentsUploadedDuringManualReviewReturnsToPackageCheck() throws Exception {
        when(activities.checkDocumentPackage(5)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(5)).thenReturn(DecisionResult.UNDER_REVIEW, DecisionResult.REJECTED);

        ApplicationWorkflow workflow = start(5);
        testEnv.sleep(Duration.ofSeconds(1));
        verify(activities, times(1)).applyDecision(5);

        workflow.documentsUploaded();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(2)).checkDocumentPackage(5);
        verify(activities, times(2)).runScoring(5);
        verify(activities, times(2)).applyDecision(5);
    }

    @Test
    void declineSignalCompletesWithCancelled() throws Exception {
        when(activities.checkDocumentPackage(6)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(6)).thenReturn(DecisionResult.APPROVED);
        when(activities.approvalDeadline(6)).thenReturn(OffsetDateTime.now().plusDays(14));
        when(activities.advanceApproval(6)).thenReturn(ApprovalState.CANCELLED);

        ApplicationWorkflow workflow = start(6);
        testEnv.sleep(Duration.ofSeconds(1));
        workflow.declined();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.CANCELLED);
    }

    @Test
    void expiryTimerClosesTheOffer() throws Exception {
        when(activities.checkDocumentPackage(7)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(7)).thenReturn(DecisionResult.APPROVED);
        when(activities.approvalDeadline(7)).thenReturn(OffsetDateTime.now().plusSeconds(2));
        when(activities.advanceApproval(7)).thenReturn(ApprovalState.EXPIRED);

        ApplicationWorkflow workflow = start(7);
        testEnv.sleep(Duration.ofDays(1));

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.EXPIRED);
        verify(activities).advanceApproval(7);
    }

    @Test
    void manualIssuanceSignalCompletesWithIssued() throws Exception {
        when(activities.checkDocumentPackage(8)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(8)).thenReturn(DecisionResult.APPROVED);
        when(activities.approvalDeadline(8)).thenReturn(OffsetDateTime.now().plusDays(14));
        when(activities.advanceApproval(8)).thenReturn(ApprovalState.ISSUED);

        ApplicationWorkflow workflow = start(8);
        testEnv.sleep(Duration.ofSeconds(1));
        workflow.issuedManually();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.ISSUED);
    }

    @Test
    void failedStepIsEscalatedAfterAllAttemptsAndTheWorkflowKeepsWaiting() throws Exception {
        when(activities.checkDocumentPackage(9)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.runScoring(9)).thenThrow(new IllegalStateException("БКИ недоступно"));

        ApplicationWorkflow workflow = start(9);
        testEnv.sleep(Duration.ofSeconds(30));

        verify(activities, times(5)).runScoring(9);
        verify(activities).escalate(9, "runScoring");
        verify(activities, never()).applyDecision(9);
        assertThat(WorkflowStub.fromTyped(workflow).describe().getStatus())
                .isEqualTo(WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_RUNNING);
    }

    @Test
    void officerDecisionAfterEscalationContinuesThePipeline() throws Exception {
        when(activities.checkDocumentPackage(10)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.runScoring(10))
                .thenThrow(new IllegalStateException("БКИ недоступно"))
                .thenThrow(new IllegalStateException("БКИ недоступно"))
                .thenThrow(new IllegalStateException("БКИ недоступно"))
                .thenThrow(new IllegalStateException("БКИ недоступно"))
                .thenThrow(new IllegalStateException("БКИ недоступно"))
                .thenReturn(ScoringStepResult.CALCULATED);
        when(activities.applyDecision(10)).thenReturn(DecisionResult.REJECTED);

        ApplicationWorkflow workflow = start(10);
        testEnv.sleep(Duration.ofSeconds(30));
        verify(activities).escalate(10, "runScoring");

        // Специалист пересчитал скоринг: активность шага повторяется по сигналу.
        workflow.officerDecision();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(6)).runScoring(10);
        verify(activities).applyDecision(10);
    }

    @Test
    void nonRetryableFailureIsEscalatedAfterTheFirstAttempt() throws Exception {
        when(activities.checkDocumentPackage(11)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.runScoring(11)).thenThrow(new IllegalArgumentException("некорректные условия"));

        start(11);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).runScoring(11);
        verify(activities).escalate(11, "runScoring");
    }

    @Test
    void failedDocumentCheckIsEscalatedAsItsOwnStep() throws Exception {
        when(activities.checkDocumentPackage(12)).thenThrow(new IllegalStateException("хранилище недоступно"));

        start(12);
        testEnv.sleep(Duration.ofSeconds(30));

        verify(activities, times(5)).checkDocumentPackage(12);
        verify(activities).escalate(12, "checkDocumentPackage");
        verify(activities, never()).runScoring(12);
    }

    @Test
    void escalationOutsidePipelineStepsDoesNotWaitForOfficer() throws Exception {
        when(activities.checkDocumentPackage(13)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.runScoring(13)).thenThrow(failures(5)).thenReturn(ScoringStepResult.CALCULATED);
        // Параллельное действие уже увело заявку дальше: эскалация неприменима.
        when(activities.escalate(13, "runScoring")).thenReturn(EscalationOutcome.NOT_APPLICABLE);
        when(activities.applyDecision(13)).thenReturn(DecisionResult.REJECTED);

        ApplicationWorkflow workflow = start(13);

        // Сигнала офицера нет: воркфлоу перечитывает состояние и продолжает сам.
        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(6)).runScoring(13);
        verify(activities).applyDecision(13);
    }

    @Test
    void escalationActivityFailureKeepsTheWorkflowAliveAndRetries() throws Exception {
        when(activities.checkDocumentPackage(14)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.runScoring(14)).thenThrow(failures(10)).thenReturn(ScoringStepResult.CALCULATED);
        // Первая эскалация не прошла (БД недоступна), вторая — успешна.
        when(activities.escalate(14, "runScoring")).thenThrow(failures(5)).thenReturn(EscalationOutcome.ESCALATED);
        when(activities.applyDecision(14)).thenReturn(DecisionResult.REJECTED);

        ApplicationWorkflow workflow = start(14);
        testEnv.sleep(Duration.ofMinutes(5));

        verify(activities, times(10)).runScoring(14);
        verify(activities, times(6)).escalate(14, "runScoring");
        assertThat(WorkflowStub.fromTyped(workflow).describe().getStatus())
                .isEqualTo(WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_RUNNING);

        workflow.officerDecision();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(11)).runScoring(14);
    }

    @Test
    void issuanceFailureKeepsTheWorkflowAliveUntilManualIssuance() throws Exception {
        when(activities.checkDocumentPackage(15)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(15)).thenReturn(DecisionResult.APPROVED);
        when(activities.approvalDeadline(15)).thenReturn(OffsetDateTime.now().plusDays(14));
        CountDownLatch retryStarted = new CountDownLatch(1);
        CountDownLatch retryHeld = new CountDownLatch(1);
        when(activities.advanceApproval(15)).thenThrow(failures(5)).thenAnswer(invocation -> {
            // Удерживаем повторный вызов, чтобы проверить живой воркфлоу.
            retryStarted.countDown();
            retryHeld.await(10, TimeUnit.SECONDS);
            return ApprovalState.ISSUED;
        });

        ApplicationWorkflow workflow = start(15);
        testEnv.sleep(Duration.ofSeconds(1));
        workflow.issuedManually();
        // Пять попыток выдачи исчерпаны: воркфлоу ловит сбой и остаётся живым.
        testEnv.sleep(Duration.ofMinutes(5));

        assertThat(WorkflowStub.fromTyped(workflow).describe().getStatus())
                .isEqualTo(WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_RUNNING);

        workflow.issuedManually();
        assertThat(retryStarted.await(10, TimeUnit.SECONDS)).isTrue();
        retryHeld.countDown();

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.ISSUED);
    }

    @Test
    void kickOffSignalStartsThePipelineOnlyOnce() throws Exception {
        when(activities.checkDocumentPackage(16)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(16)).thenReturn(DecisionResult.UNDER_REVIEW);

        ApplicationWorkflow workflow = startWithKickOffSignal(16);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).checkDocumentPackage(16);
        verify(activities, times(1)).runScoring(16);
        verify(activities, times(1)).applyDecision(16);
    }

    @Test
    void kickOffSignalDoesNotRepeatThePackageCheckWhenDocumentsAreMissing() throws Exception {
        when(activities.checkDocumentPackage(17))
                .thenReturn(DocumentCheckResult.NEEDS_DOCUMENTS, DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(17)).thenReturn(DecisionResult.REJECTED);

        ApplicationWorkflow workflow = startWithKickOffSignal(17);
        testEnv.sleep(Duration.ofSeconds(1));

        verify(activities, times(1)).checkDocumentPackage(17);
        verify(activities, never()).runScoring(17);

        // Клиент догрузил документы: это уже настоящий повод проверить пакет заново.
        WorkflowStub.fromTyped(workflow).signal(WorkflowSignals.DOCUMENTS_UPLOADED);

        assertThat(result(workflow)).isEqualTo(ApplicationWorkflowOutcome.REJECTED);
        verify(activities, times(2)).checkDocumentPackage(17);
        verify(activities, times(1)).runScoring(17);
        verify(activities, times(1)).applyDecision(17);
    }

    @Test
    void repeatedStartDoesNotCreateSecondInstance() {
        when(activities.checkDocumentPackage(4)).thenReturn(DocumentCheckResult.COMPLETE);
        when(activities.applyDecision(4)).thenReturn(DecisionResult.UNDER_REVIEW);

        start(4);
        ApplicationWorkflow duplicate = client().newWorkflowStub(ApplicationWorkflow.class, options(4));

        assertThatThrownBy(() -> WorkflowClient.start(duplicate::run, new ApplicationWorkflowInput(4)))
                .isInstanceOf(WorkflowExecutionAlreadyStarted.class);

        testEnv.sleep(Duration.ofSeconds(1));
        verify(activities, times(1)).checkDocumentPackage(4);
    }

    private ApplicationWorkflow start(long applicationId) {
        ApplicationWorkflow workflow = client().newWorkflowStub(ApplicationWorkflow.class, options(applicationId));
        WorkflowClient.start(workflow::run, new ApplicationWorkflowInput(applicationId));
        return workflow;
    }

    /** Так же, как outbox: отсутствующий воркфлоу создаётся и одновременно получает сигнал. */
    private ApplicationWorkflow startWithKickOffSignal(long applicationId) {
        ApplicationWorkflow workflow = client().newWorkflowStub(ApplicationWorkflow.class, options(applicationId));
        WorkflowStub.fromTyped(workflow)
                .signalWithStart(WorkflowSignals.DOCUMENTS_UPLOADED, new Object[0], new Object[] {
                    new ApplicationWorkflowInput(applicationId)
                });
        return workflow;
    }

    private ApplicationWorkflowOutcome result(ApplicationWorkflow workflow) throws Exception {
        return WorkflowStub.fromTyped(workflow).getResult(10, TimeUnit.SECONDS, ApplicationWorkflowOutcome.class);
    }

    private WorkflowClient client() {
        return testEnv.getWorkflowClient();
    }

    /** Последовательность одинаковых технических сбоев для политики ретраев активности. */
    private static IllegalStateException[] failures(int count) {
        IllegalStateException[] failures = new IllegalStateException[count];
        for (int attempt = 0; attempt < count; attempt++) {
            failures[attempt] = new IllegalStateException("Сервис временно недоступен");
        }
        return failures;
    }

    private static WorkflowOptions options(long applicationId) {
        return WorkflowOptions.newBuilder()
                .setTaskQueue(PipelineTaskQueues.APPLICATION)
                .setWorkflowId(ApplicationWorkflowIds.of(applicationId))
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
                .build();
    }
}
