package ru.vivt.creditpipeline.smoke;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.pipeline.usecase.model.PipelineExecution;
import ru.vivt.creditpipeline.pipeline.usecase.port.in.ManageApplicationPipeline;

/**
 * Временный REST-вход спайка 21: запускает воркфлоу из потока запроса, отправляет сигнал и
 * отдаёт состояние. Эндпоинт включается только флагом {@code APP_PIPELINE_SMOKE_ENABLED} и
 * исчезнет в тикете 23, когда старт конвейера переедет в {@code POST /applications/{id}/submit}.
 */
@RestController
@RequestMapping("/api/v1/pipeline-smoke")
@ConditionalOnProperty(prefix = "app.pipeline", name = "smoke-enabled", havingValue = "true")
public class PipelineSmokeController {

    private final ManageApplicationPipeline pipeline;

    public PipelineSmokeController(ManageApplicationPipeline pipeline) {
        this.pipeline = pipeline;
    }

    @PostMapping("/{applicationId}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public WorkflowResponse start(@PathVariable long applicationId) {
        return new WorkflowResponse(pipeline.start(applicationId));
    }

    @PostMapping("/{applicationId}/signal-with-start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public WorkflowResponse signalWithStart(@PathVariable long applicationId) {
        return new WorkflowResponse(pipeline.signalWithStart(applicationId));
    }

    @PostMapping("/{applicationId}/sign")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void sign(@PathVariable long applicationId) {
        pipeline.sign(applicationId);
    }

    @GetMapping("/{applicationId}")
    public PipelineExecution execution(@PathVariable long applicationId) {
        return pipeline.execution(applicationId);
    }

    public record WorkflowResponse(String workflowId) {}
}
