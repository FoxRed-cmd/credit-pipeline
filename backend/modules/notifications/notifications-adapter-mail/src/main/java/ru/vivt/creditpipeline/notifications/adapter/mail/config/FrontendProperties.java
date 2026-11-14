package ru.vivt.creditpipeline.notifications.adapter.mail.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Базовый адрес SPA для ссылок в письмах. Рекорд читает единственный ключ
 * {@code app.frontend-base-url}; остальные свойства пространства {@code app} биндер
 * игнорирует.
 */
@ConfigurationProperties("app")
public record FrontendProperties(String frontendBaseUrl) {}
