package ru.vivt.creditpipeline.identity.adapter.sms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки мок-шлюза SMS.
 *
 * @param mock демо-профиль: код пишется в лог и возвращается как {@code debugCode}
 */
@ConfigurationProperties("app.sms")
public record SmsProperties(boolean mock) {}
