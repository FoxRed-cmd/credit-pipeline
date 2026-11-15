package ru.vivt.creditpipeline.pipeline.adapter.temporal.workflow;

import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ActivityFailure;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.applications.api.model.EscalationOutcome;
import ru.vivt.creditpipeline.decision.api.model.DecisionResult;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.pipeline.adapter.temporal.activity.PipelineActivities;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;

/**
 * Конвейер заявки: проверка пакета, скоринг и кредитная политика. Воркфлоу не пишет
 * бизнес-состояние сам: активности вызывают use case'ы, а статус читается из PostgreSQL.
 * Сигналы лишь поднимают флаг и будят ожидание; повторная проверка читает актуальное
 * состояние из базы. Стартовый {@code documentsUploaded}, которым {@code signalWithStart}
 * запускает экземпляр, означает запуск, а не повторную загрузку, и гасится до первого прохода.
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
    /** Пауза перед повтором шага или выдачи после технического сбоя активности. */
    private static final Duration FAILURE_RETRY = Duration.ofMinutes(1);

    private static final int ACTIVITY_ATTEMPTS = 5;
    private static final Duration RETRY_INITIAL_INTERVAL = Duration.ofSeconds(1);
    private static final double RETRY_BACKOFF = 2.0;
    private static final Duration RETRY_MAX_INTERVAL = Duration.ofSeconds(30);

    /** Изменение поведения для уже запущенных экземпляров: см. {@code run}. */
    private static final String IGNORE_KICKOFF_SIGNAL = "ignore-kickoff-documents-uploaded";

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

        // Команда SUBMITTED доставляется через signalWithStart, и SDK гарантирует порядок
        // «initialize → обработчик сигнала → тело воркфлоу» (ADR 0018 §1). Значит, здесь
        // стартовый documentsUploaded уже поднят, и он означает запуск, а не повторную
        // загрузку: первый проход сам читает актуальный пакет. Без сброса сигнал будил
        // первое же ожидание — проверка пакета шла второй раз в NEEDS_DOCUMENTS, а в
        // UNDER_REVIEW повторялся весь конвейер (проверка, скоринг, решение).
        //
        // Правка меняет набор команд, поэтому закрыта версией: экземпляры, запущенные до
        // неё, доигрывают историю по-старому и не падают на недетерминизме. Когда таких
        // запусков не останется, ветку с DEFAULT_VERSION можно убрать (тикет 28).
        if (Workflow.getVersion(IGNORE_KICKOFF_SIGNAL, Workflow.DEFAULT_VERSION, 1) >= 1) {
            documentsUploaded = false;
        }

        while (true) {
            DecisionResult decision;
            try {
                waitForDocuments(activities, input.applicationId());
                activities.runScoring(input.applicationId());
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
     *
     * <p>Исход активности решает, чего ждать. {@code NOT_APPLICABLE} значит, что заявка уже
     * вышла из шага (шаг закоммитился до сбоя ответа или параллельное действие увело
     * статус дальше): ждать офицера нечего, цикл сразу перечитывает состояние. Если сама
     * эскалация не прошла (БД недоступна), воркфлоу не падает: пауза и повтор шага.
     */
    private void awaitOfficerAfterEscalation(
            PipelineActivities activities, long applicationId, ActivityFailure failure) {
        EscalationOutcome outcome;
        try {
            outcome = activities.escalate(applicationId, failure.getActivityType());
        } catch (ActivityFailure escalationFailure) {
            Workflow.sleep(FAILURE_RETRY);
            return;
        }
        if (outcome == EscalationOutcome.NOT_APPLICABLE) {
            return;
        }
        Workflow.await(() -> officerDecision || documentsUploaded);
        officerDecision = false;
        documentsUploaded = false;
    }

    /**
     * Ждёт подпись, отказ или истечение срока. После каждого пробуждения активность
     * применяет переход по текущему статусу заявки, поэтому гонка таймера и подписи
     * разрешается в пользу одного перехода.
     *
     * <p>Сбой выдачи после подписи не завершает воркфлоу (ADR 0018 §5): пауза в минуту,
     * затем повтор. Экземпляр остаётся живым и по-прежнему реагирует на {@code signed},
     * {@code declined} и аварийный {@code issuedManually}.
     */
    private ApplicationWorkflowOutcome completeOffer(PipelineActivities activities, long applicationId) {
        while (true) {
            try {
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
            } catch (ActivityFailure failure) {
                // Сигнал, разбудивший ожидание, не теряется: если он уже пришёл, повтор
                // произойдёт сразу; иначе ждём минуту и пробуем снова.
                Workflow.await(FAILURE_RETRY, () -> approvalChanged);
                approvalChanged = false;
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
