package ru.vivt.creditpipeline.accounts.api.error;

/**
 * Admin API Keycloak недоступен или отклонил служебный вход. API отвечает
 * {@code 503 /errors/keycloak-unavailable} и не роняет страницу админки.
 */
public class KeycloakUnavailableException extends RuntimeException {

    public KeycloakUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
