package ru.vivt.creditpipeline.notifications.adapter.mail.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Настройки шедуллера outbox: пачка, которую он забирает за проход. Признак включения и
 * интервал читают {@code @ConditionalOnProperty} и {@code @Scheduled}.
 */
@ConfigurationProperties("app.notifications.relay")
public record NotificationRelayProperties(
        @DefaultValue("20") int batchSize) {

    public NotificationRelayProperties {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("app.notifications.relay.batch-size должен быть положительным");
        }
    }
}
