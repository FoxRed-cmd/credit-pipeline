package ru.vivt.creditpipeline.pipeline.api.workflow;

import java.time.Duration;

/** Тайминги процесса, которые должны совпадать у воркфлоу, тестов и документации. */
public final class PipelineDurations {

    /** Срок, в течение которого одобренная заявка ждёт подписи клиента. */
    public static final Duration OFFER_VALIDITY = Duration.ofDays(14);

    private PipelineDurations() {}
}
