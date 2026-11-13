package ru.vivt.creditpipeline.pipeline.adapter.temporal.activity;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.pipeline.usecase.port.in.RecordPipelineStep;

/**
 * Активность делегирует сценарию: бизнес-правила остаются в use case бизнес-модуля, а
 * адаптер только связывает их с Temporal. Имя бина задано явно — на него ссылается
 * {@code spring.temporal.workers[0].activity-beans}.
 */
@Component("pipelineActivities")
public class PipelineActivitiesImpl implements PipelineActivities {

    private final RecordPipelineStep recordPipelineStep;

    public PipelineActivitiesImpl(RecordPipelineStep recordPipelineStep) {
        this.recordPipelineStep = recordPipelineStep;
    }

    @Override
    public String recordStep(long applicationId, String step) {
        return recordPipelineStep.record(applicationId, step);
    }
}
