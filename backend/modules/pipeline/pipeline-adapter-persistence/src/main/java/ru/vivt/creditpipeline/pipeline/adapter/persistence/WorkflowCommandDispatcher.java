package ru.vivt.creditpipeline.pipeline.adapter.persistence;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.config.WorkflowRelayProperties;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.CommandSender;

/**
 * Забирает пачку команд, отправляет их в Temporal и фиксирует результат в одной транзакции.
 *
 * <p>Команда отправляется, пока держится блокировка строки. Если процесс упал после
 * отправки и до коммита, отметка откатится и команда уйдёт повторно — получатель
 * идемпотентен (фиксированный Workflow ID, {@code REJECT_DUPLICATE},
 * {@code signalWithStart}). Ошибка отправки возвращает команду в {@code PENDING} с
 * backoff, после исчерпания попыток — {@code DEAD}.
 *
 * <p>Порядок команд одной заявки сохраняется: если команда не отправилась, следующие
 * команды этой заявки в текущей пачке пропускаются, а SQL не отдаёт их, пока предыдущая
 * строка не доставлена.
 */
@Component
class WorkflowCommandDispatcher {

    private static final int MAX_ERROR_LENGTH = 2000;

    private final WorkflowCommandQueue commands;
    private final CommandSender sender;
    private final WorkflowRelayProperties properties;
    private final Clock clock;

    WorkflowCommandDispatcher(
            WorkflowCommandQueue commands, CommandSender sender, WorkflowRelayProperties properties, Clock clock) {
        this.commands = commands;
        this.sender = sender;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public int dispatchBatch() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<DueWorkflowCommand> batch = commands.lockDueBatch(now, properties.batchSize());
        Set<Long> blockedApplications = new HashSet<>();
        int sent = 0;

        for (DueWorkflowCommand command : batch) {
            if (blockedApplications.contains(command.applicationId())) {
                continue;
            }
            try {
                send(command);
            } catch (RuntimeException failure) {
                blockedApplications.add(command.applicationId());
                recordFailure(command, now, failure);
                continue;
            }
            commands.markSent(command.id(), now);
            sent++;
        }
        return sent;
    }

    private void send(DueWorkflowCommand command) {
        ApplicationWorkflowInput input = new ApplicationWorkflowInput(command.applicationId());
        sender.signalWithStart(input, command.type().signal());
    }

    private void recordFailure(DueWorkflowCommand command, OffsetDateTime now, RuntimeException failure) {
        int attempts = command.attempts() + 1;
        String error = describe(failure);
        if (attempts >= properties.maxAttempts()) {
            commands.markDead(command.id(), attempts, error);
            return;
        }
        commands.reschedule(command.id(), attempts, now.plus(backoff(attempts)), error);
    }

    private Duration backoff(int attempts) {
        Duration delay = properties.initialBackoff().multipliedBy(1L << (attempts - 1));
        return delay.compareTo(properties.maxBackoff()) > 0 ? properties.maxBackoff() : delay;
    }

    private static String describe(RuntimeException failure) {
        String message = failure.getMessage();
        String description = message == null
                ? failure.getClass().getSimpleName()
                : failure.getClass().getSimpleName() + ": " + message;
        return description.length() <= MAX_ERROR_LENGTH ? description : description.substring(0, MAX_ERROR_LENGTH);
    }
}
