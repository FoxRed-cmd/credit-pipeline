package ru.vivt.creditpipeline.pipeline.adapter.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.entity.WorkflowCommandEntity;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.repository.WorkflowCommandJpaRepository;

/**
 * JPA-реализация хранилища outbox. Методы вызываются внутри транзакции релея, поэтому
 * {@code FOR UPDATE SKIP LOCKED} держит строки до коммита: падение после отправки
 * откатит отметку и команда отправится ещё раз (at-least-once).
 */
@Component
class JpaWorkflowCommandQueue implements WorkflowCommandQueue {

    private final WorkflowCommandJpaRepository commands;

    JpaWorkflowCommandQueue(WorkflowCommandJpaRepository commands) {
        this.commands = commands;
    }

    @Override
    public List<DueWorkflowCommand> lockDueBatch(OffsetDateTime now, int batchSize) {
        return commands.lockDueBatch(now, batchSize).stream()
                .map(command -> new DueWorkflowCommand(
                        command.getId(), command.getApplicationId(), command.getCommandType(), command.getAttempts()))
                .toList();
    }

    @Override
    public void markSent(long commandId, OffsetDateTime sentAt) {
        command(commandId).markSent(sentAt);
    }

    @Override
    public void reschedule(long commandId, int attempts, OffsetDateTime nextAttemptAt, String lastError) {
        command(commandId).reschedule(attempts, nextAttemptAt, lastError);
    }

    @Override
    public void markDead(long commandId, int attempts, String lastError) {
        command(commandId).markDead(attempts, lastError);
    }

    private WorkflowCommandEntity command(long commandId) {
        return commands.findById(commandId)
                .orElseThrow(() -> new IllegalStateException("Команда outbox %d исчезла".formatted(commandId)));
    }
}
