package ru.vivt.creditpipeline.notifications.adapter.mail.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Адрес отправителя писем. Домен демонстрационный: Mailpit принимает любое письмо, а боевой
 * SMTP подставляет реальный адрес из окружения.
 */
@ConfigurationProperties("app.notifications.mail")
public record MailProperties(
        @DefaultValue("noreply@credit-pipeline.local") String from) {}
