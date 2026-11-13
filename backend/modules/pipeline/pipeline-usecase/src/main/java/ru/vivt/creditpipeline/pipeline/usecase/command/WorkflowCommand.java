package ru.vivt.creditpipeline.pipeline.usecase.command;

import java.util.Map;

/**
 * Команда воркфлоу, которую событие оставляет в транзакционном outbox. Получатель читает
 * состояние из PostgreSQL, поэтому payload — необязательный снимок для диагностики, а не
 * источник истины (ADR 0018).
 */
public record WorkflowCommand(long applicationId, WorkflowCommandType type, Map<String, Object> payload) {

    public WorkflowCommand {
        if (applicationId <= 0) {
            throw new IllegalArgumentException("applicationId должен быть положительным");
        }
        if (type == null) {
            throw new IllegalArgumentException("type обязателен");
        }
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }

    public static WorkflowCommand of(long applicationId, WorkflowCommandType type) {
        return new WorkflowCommand(applicationId, type, Map.of());
    }
}
