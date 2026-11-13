package ru.vivt.creditpipeline.pipeline.usecase.result;

import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowOutcome;

/** Снимок выполнения: идёт процесс, завершился или экземпляра ещё нет. */
public record PipelineExecution(PipelineStatus status, ApplicationWorkflowOutcome outcome) {

    public static PipelineExecution running() {
        return new PipelineExecution(PipelineStatus.RUNNING, null);
    }

    public static PipelineExecution completed(ApplicationWorkflowOutcome outcome) {
        return new PipelineExecution(PipelineStatus.COMPLETED, outcome);
    }

    public static PipelineExecution notFound() {
        return new PipelineExecution(PipelineStatus.NOT_FOUND, null);
    }
}
