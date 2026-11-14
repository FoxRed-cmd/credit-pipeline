package ru.vivt.creditpipeline.accounts.adapter.keycloak;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Доступ к Admin API Keycloak. Служебный клиент {@code credit-pipeline-admin} имеет
 * роли {@code manage-users} и {@code view-users} в {@code realm-management}.
 */
@ConfigurationProperties("app.keycloak")
public record KeycloakAdminProperties(
        @DefaultValue("http://localhost:8081") String baseUrl,
        @DefaultValue("credit-pipeline") String realm,
        @DefaultValue("credit-pipeline-admin") String clientId,
        @DefaultValue("") String clientSecret) {}
