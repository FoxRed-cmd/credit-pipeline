package ru.vivt.creditpipeline.pipeline.api.workflow;

/**
 * Имена сигналов воркфлоу. Строки — часть внешнего контракта Temporal: переименование
 * ломает уже запущенные экземпляры, поэтому они собраны в одном месте.
 */
public final class WorkflowSignals {

    /** Клиент подписал договор: ожидание одобрения завершается досрочно. */
    public static final String SIGN = "sign";

    private WorkflowSignals() {}
}
