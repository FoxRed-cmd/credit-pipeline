package ru.vivt.creditpipeline.pipeline.usecase.model;

/** Состояние экземпляра воркфлоу, которое отдают smoke-эндпоинт и будущий релей. */
public enum PipelineStatus {
    RUNNING,
    COMPLETED,
    NOT_FOUND
}
