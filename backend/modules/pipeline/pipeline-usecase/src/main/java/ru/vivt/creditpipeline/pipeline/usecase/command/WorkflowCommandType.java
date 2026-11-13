package ru.vivt.creditpipeline.pipeline.usecase.command;

import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;

/**
 * Команда, которую внешнее событие оставляет в outbox. Тип — внутренний словарь модуля
 * оркестрации: по нему релей решает, какой сигнал отправить воркфлоу.
 */
public enum WorkflowCommandType {
    /**
     * Первая отправка заявки создаёт воркфлоу, повторная (resubmit после документов) будит
     * уже запущенный экземпляр тем же сигналом.
     */
    SUBMITTED(WorkflowSignals.DOCUMENTS_UPLOADED),
    SIGN(WorkflowSignals.SIGN),
    DECLINE(WorkflowSignals.DECLINE),
    OFFICER_DECISION(WorkflowSignals.OFFICER_DECISION),
    ISSUE_MANUALLY(WorkflowSignals.ISSUE_MANUALLY);

    private final String signal;

    WorkflowCommandType(String signal) {
        this.signal = signal;
    }

    public String signal() {
        return signal;
    }
}
