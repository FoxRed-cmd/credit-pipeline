package ru.vivt.creditpipeline.pipeline.api.workflow;

/**
 * Единственный экземпляр воркфлоу на заявку: идентификатор фиксирован, поэтому повторный
 * старт с {@code REJECT_DUPLICATE} не создаёт второй экземпляр (ADR 0018).
 */
public final class ApplicationWorkflowIds {

    public static final String PREFIX = "application-";

    private ApplicationWorkflowIds() {}

    public static String of(long applicationId) {
        return PREFIX + applicationId;
    }
}
