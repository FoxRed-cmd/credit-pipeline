package ru.vivt.creditpipeline.pipeline.adapter.temporal.activity;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

/**
 * Активности конвейера. Каждая возвращает состояние, а не факт выполнения: повтор после
 * коммита обязан вернуть тот же результат (ADR 0018). В спайке одна активность возвращает
 * метку шага.
 */
@ActivityInterface
public interface PipelineActivities {

    @ActivityMethod(name = "recordStep")
    String recordStep(long applicationId, String step);
}
