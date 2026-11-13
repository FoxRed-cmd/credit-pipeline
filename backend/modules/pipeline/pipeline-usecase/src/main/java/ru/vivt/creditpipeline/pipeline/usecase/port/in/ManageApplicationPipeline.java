package ru.vivt.creditpipeline.pipeline.usecase.port.in;

import ru.vivt.creditpipeline.pipeline.usecase.result.PipelineExecution;

/**
 * Команды управления воркфлоу заявки. Во время спайка вызывается smoke-эндпоинтом; в
 * рабочей схеме те же команды ставит в outbox транзакционный релей (тикет 22).
 */
public interface ManageApplicationPipeline {

    /** Запускает воркфлоу; повторный старт с тем же ID не создаёт второй экземпляр. */
    String start(long applicationId);

    /** Стартует воркфлоу и сразу отправляет сигнал подписи — идемпотентный resume. */
    String signalWithStart(long applicationId);

    /** Отправляет сигнал подписи уже запущенному воркфлоу. */
    void sign(long applicationId);

    PipelineExecution execution(long applicationId);
}
