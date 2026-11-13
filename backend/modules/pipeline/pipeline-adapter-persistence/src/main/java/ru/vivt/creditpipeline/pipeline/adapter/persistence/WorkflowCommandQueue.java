package ru.vivt.creditpipeline.pipeline.adapter.persistence;

import java.time.OffsetDateTime;
import java.util.List;

/** Хранилище outbox в терминах релея: забрать готовые, отметить результат. */
interface WorkflowCommandQueue {

    List<DueWorkflowCommand> lockDueBatch(OffsetDateTime now, int batchSize);

    void markSent(long commandId, OffsetDateTime sentAt);

    void reschedule(long commandId, int attempts, OffsetDateTime nextAttemptAt, String lastError);

    void markDead(long commandId, int attempts, String lastError);
}
