package ru.vivt.creditpipeline.pipeline.usecase.port.out;

import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommand;

/**
 * Транзакционный outbox команд воркфлоу. Реализация пишет строку в
 * {@code pipeline.workflow_commands} в транзакции вызывающего, поэтому команда и смена
 * статуса коммитятся вместе (ADR 0018).
 */
public interface WorkflowCommands {

    void enqueue(WorkflowCommand command);
}
