package ru.vivt.creditpipeline.pipeline.usecase.port.in;

/**
 * Шаг конвейера, который выполняет активность. Спайк пишет шаг в лог; в рабочей схеме
 * сценарий меняет статус заявки в PostgreSQL и остаётся идемпотентным при повторе.
 */
public interface RecordPipelineStep {

    String record(long applicationId, String step);
}
