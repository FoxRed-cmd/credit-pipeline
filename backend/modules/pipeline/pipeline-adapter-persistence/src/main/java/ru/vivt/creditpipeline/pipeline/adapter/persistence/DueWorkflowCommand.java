package ru.vivt.creditpipeline.pipeline.adapter.persistence;

import ru.vivt.creditpipeline.pipeline.usecase.command.WorkflowCommandType;

/** Снимок строки outbox, с которым работает релей; JPA-сущность наружу не выходит. */
record DueWorkflowCommand(long id, long applicationId, WorkflowCommandType type, int attempts) {}
