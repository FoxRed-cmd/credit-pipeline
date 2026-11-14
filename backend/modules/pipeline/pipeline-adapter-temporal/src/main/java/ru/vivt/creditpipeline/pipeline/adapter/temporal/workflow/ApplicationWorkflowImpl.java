package ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow;

import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ActivityFailure;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;

/**
 * Конвейер заявки: проверка пакета, скоринг и кредитная политика. Воркфлоу не пишет
 * бизнес-состояние сам: активности вызывают use case'ы, а статус читается из PostgreSQL.
 * Сигналы лишь поднимают флаг и будят ожидание; повторная проверка читает актуальное
 * состояние из базы.
 *
 * <p>Шаг ретраится по политике активности, а бизнес-ошибки не ретраятся. После исчерпания
 * попыток заявка системно уходит в {@code UNDER_REVIEW}, и воркфлоу ждёт решения
 * специалиста, а не завершается (ADR 0018 §5).
 *
 * <p>После {@code APPROVED} воркфлоу ждёт подпись, отказ или таймер до
 * {@code approval_expires_at}. Выдача после подписи — тоже активность: если она не
 * прошла, остаётся аварийный ручной путь {@code issueManually}.
 *
 * <p>Экземпляр создаёт Temporal, поэтому конструктор по умолчанию обязателен, а поля не
 * должны быть {@code final}: состояние восстанавливается из истории выполнения.
 */
public class ApplicationWorkflowImpl implements ApplicationWorkflow {

    private static final Duration ACTIVITY_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration EXPIRY_RETRY = Duration.ofMinutes(1);
    private static final int ACTIVITY_ATTEMPTS = 5;
    private static final Duration RETRY_INITIAL_INTERVAL = Duration.ofSeconds(1);
    private static final double RETRY_BACKOFF = 2.0;
    private static final Duration RETRY_MAX_INTERVAL = Duration.ofSeconds(30);

    private boolean documentsUploaded;
    private boolean officerDecision;
    /** Подпись, отказ или ручная выдача: конкретный переход применяет активность. */
    private boolean approvalChanged;

    @Override
    public ApplicationWorkflowOutcome run(ApplicationWorkflowInput input) {
        PipelineActivities activities = Workflow.newActivityStub(
                PipelineActivities.class,
                ActivityOptions.newBuilder()
                        .setStartToCloseTimeout(ACTIVITY_TIMEOUT)
                        .setRetryOptions(activityRetryPolicy())
                        .build());

        while (true) {
            try {
                waitForDocuments(activities, input.applicationId());
                activities.runScoring(input.applicationId());
            } catch (ActivityFailure failure) {
                awaitOfficerAfterEscalation(activities, input.applicationId(), failure);
                continue;
            }

            DecisionResult decision;
            try {
                decision = activities.applyDecision(input.applicationId());
            } catch (ActivityFailure failure) {
                awaitOfficerAfterEscalation(activities, input.applicationId(), failure);
                continue;
            }

            while (decision == DecisionResult.UNDER_REVIEW) {
                Workflow.await(() -> officerDecision || documentsUploaded);
                if (documentsUploaded) {
                    // Специалист запросил документы: заявка ушла из UNDER_REVIEW в
                    // NEEDS_DOCUMENTS, а resubmit снова будит конвейер. Проверяем пакет заново.
                    documentsUploaded = false;
                    break;
                }
                officerDecision = false;
                decision = activities.applyDecision(input.applicationId());
            }

            if (decision == DecisionResult.REJECTED) {
                return ApplicationWorkflowOutcome.REJECTED;
            }
            if (decision == DecisionResult.APPROVED) {
                return completeOffer(activities, input.applicationId());
            }
        }
    }

    /**
     * Пять попыток с экспоненциальным backoff. Отказы статусной модели и некорректные
     * аргументы не ретраятся: повтор их не исправит, и они сразу уходят в эскалацию.
     */
    private static RetryOptions activityRetryPolicy() {
        return RetryOptions.newBuilder()
                .setInitialInterval(RETRY_INITIAL_INTERVAL)
                .setBackoffCoefficient(RETRY_BACKOFF)
                .setMaximumInterval(RETRY_MAX_INTERVAL)
                .setMaximumAttempts(ACTIVITY_ATTEMPTS)
                .setDoNotRetry(
                        InvalidStatusTransitionException.class.getName(), IllegalArgumentException.class.getName())
                .build();
    }

    /**
     * Технический сбой шага: заявка системно уходит в {@code UNDER_REVIEW}, а воркфлоу
     * остаётся живым и ждёт специалиста. После сигнала цикл перечитывает состояние
     * заявки активностями — ручное решение, пересчёт скоринга или запрос документов.
     */
    private void awaitOfficerAfterEscalation(
            PipelineActivities activities, long applicationId, ActivityFailure failure) {
        activities.escalate(applicationId, failure.getActivityType());
        Workflow.await(() -> officerDecision || documentsUploaded);
        officerDecision = false;
        documentsUploaded = false;
    }

    /**
     * Ждёт подпись, отказ или истечение срока. После каждого пробуждения активность
     * применяет переход по текущему статусу заявки, поэтому гонка таймера и подписи
     * разрешается в пользу одного перехода.
     */
    private ApplicationWorkflowOutcome completeOffer(PipelineActivities activities, long applicationId) {
        while (true) {
            OffsetDateTime deadline = activities.approvalDeadline(applicationId);
            boolean signalled = Workflow.await(until(deadline), () -> approvalChanged);
            approvalChanged = false;

            ApprovalState state = activities.advanceApproval(applicationId);
            if (state != ApprovalState.AWAITING_DECISION) {
                return switch (state) {
                    case ISSUED -> ApplicationWorkflowOutcome.ISSUED;
                    case CANCELLED -> ApplicationWorkflowOutcome.CANCELLED;
                    case EXPIRED -> ApplicationWorkflowOutcome.EXPIRED;
                    case AWAITING_DECISION -> throw new IllegalStateException("Недостижимо");
                };
            }
            if (!signalled) {
                // Таймер сработал, а часы приложения ещё не перешли дедлайн: повторяем без спешки.
                Workflow.sleep(EXPIRY_RETRY);
            }
        }
    }

    private static Duration until(OffsetDateTime deadline) {
        if (deadline == null) {
            return Duration.ZERO;
        }
        long millis = deadline.toInstant().toEpochMilli() - Workflow.currentTimeMillis();
        return Duration.ofMillis(Math.max(0, millis));
    }

    private DocumentCheckResult waitForDocuments(PipelineActivities activities, long applicationId) {
        DocumentCheckResult documents = activities.checkDocumentPackage(applicationId);
        while (documents == DocumentCheckResult.NEEDS_DOCUMENTS) {
            Workflow.await(() -> documentsUploaded);
            documentsUploaded = false;
            documents = activities.checkDocumentPackage(applicationId);
        }
        return documents;
    }

    @Override
    public void documentsUploaded() {
        documentsUploaded = true;
    }

    @Override
    public void officerDecision() {
        officerDecision = true;
    }

    @Override
    public void signed() {
        approvalChanged = true;
    }

    @Override
    public void declined() {
        approvalChanged = true;
    }

    @Override
    public void issuedManually() {
        approvalChanged = true;
    }
}
