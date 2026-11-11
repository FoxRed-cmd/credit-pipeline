package ru.vivt.creditpipeline.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки проверки JWT.
 *
 * @param issuer     ожидаемый claim {@code iss}; снаружи Keycloak доступен по localhost:8081
 * @param jwkSetUri  адрес JWKS; внутри compose-сети Keycloak доступен как keycloak:8080
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(String issuer, String jwkSetUri) {}
