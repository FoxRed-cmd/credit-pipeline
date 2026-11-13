package ru.vivt.creditpipeline.pipeline.api.workflow;

/** Чем закончилось ожидание подписи: сигналом или истечением 14-дневного таймера. */
public enum ApplicationWorkflowOutcome {
    SIGNED,
    EXPIRED
}
