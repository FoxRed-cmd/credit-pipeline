package ru.vivt.creditpipeline.pipeline.adapter.persistence;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.entity.WorkflowCommandEntity;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.entity.WorkflowCommandStatus;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.repository.WorkflowCommandJpaRepository;
import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommand;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.WorkflowCommands;

/**
 * Пишет команду в {@code pipeline.workflow_commands}. Метод требует транзакцию
 * вызывающего ({@link Propagation#MANDATORY}): событие без транзакции не должно молча
 * закоммитить команду отдельно от смены статуса.
 */
@Component
class WorkflowCommandsPersistenceAdapter implements WorkflowCommands {

    private final WorkflowCommandJpaRepository commands;
    private final Clock clock;

    WorkflowCommandsPersistenceAdapter(WorkflowCommandJpaRepository commands, Clock clock) {
        this.commands = commands;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(WorkflowCommand command) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        commands.save(new WorkflowCommandEntity(
                command.applicationId(),
                command.type(),
                command.payload(),
                WorkflowCommandStatus.PENDING,
                0,
                now,
                now));
    }
}
