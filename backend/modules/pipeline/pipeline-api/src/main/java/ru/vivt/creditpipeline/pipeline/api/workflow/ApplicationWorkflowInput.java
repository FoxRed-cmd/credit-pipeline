package ru.vivt.creditpipeline.pipeline.api.workflow;

/**
 * Вход воркфлоу заявки. Пока это только идентификатор: остальное состояние живёт в
 * PostgreSQL, а воркфлоу хранит лишь управляющие флаги (ADR 0018).
 */
public record ApplicationWorkflowInput(long applicationId) {

    public ApplicationWorkflowInput {
        if (applicationId <= 0) {
            throw new IllegalArgumentException("applicationId должен быть положительным");
        }
    }
}
