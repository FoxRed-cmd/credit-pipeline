package ru.vivt.creditpipeline.pipeline.usecase.result;

/** Состояние экземпляра воркфлоу, которое отдают smoke-эндпоинт и будущий релей. */
public enum PipelineStatus {
    RUNNING,
    COMPLETED,
    NOT_FOUND
}
