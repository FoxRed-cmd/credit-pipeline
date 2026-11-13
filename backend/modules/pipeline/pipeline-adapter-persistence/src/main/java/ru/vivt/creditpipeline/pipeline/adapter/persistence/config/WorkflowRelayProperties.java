package ru.vivt.creditpipeline.pipeline.adapter.persistence.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Настройки релея outbox. Интервал и признак включения читает {@code @Scheduled}/
 * {@code @ConditionalOnProperty}; пачка и повторы нужны диспетчеру.
 */
@ConfigurationProperties("app.pipeline.relay")
public record WorkflowRelayProperties(
        @DefaultValue("50") int batchSize,
        @DefaultValue("5") int maxAttempts,
        @DefaultValue("2s") Duration initialBackoff,
        @DefaultValue("1m") Duration maxBackoff) {

    public WorkflowRelayProperties {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("app.pipeline.relay.batch-size должен быть положительным");
        }
        if (maxAttempts <= 0) {
            throw new IllegalArgumentException("app.pipeline.relay.max-attempts должен быть положительным");
        }
        if (initialBackoff.isNegative() || initialBackoff.isZero()) {
            throw new IllegalArgumentException("app.pipeline.relay.initial-backoff должен быть положительным");
        }
        if (maxBackoff.compareTo(initialBackoff) < 0) {
            throw new IllegalArgumentException("app.pipeline.relay.max-backoff не может быть меньше initial-backoff");
        }
    }
}
