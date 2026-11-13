package ru.vivt.creditpipeline.pipeline.usecase.port.out;

import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;

/**
 * Доставка команды в Temporal через {@code signalWithStart}: отсутствующий воркфлоу
 * создаётся, запущенный — получает сигнал. Повторный вызов идемпотентен: фиксированный
 * Workflow ID и {@code REJECT_DUPLICATE} не создают второй экземпляр (ADR 0018).
 */
public interface CommandSender {

    void signalWithStart(ApplicationWorkflowInput input, String signalName);
}
