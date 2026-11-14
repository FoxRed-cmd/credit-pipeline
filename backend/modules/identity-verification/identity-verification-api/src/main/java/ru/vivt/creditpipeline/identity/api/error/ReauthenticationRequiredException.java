package ru.vivt.creditpipeline.identity.api.error;

/**
 * Вход в Keycloak был больше 5 минут назад: нужен step-up перед запуском сценария.
 * API отвечает {@code 409 /errors/reauthentication-required}.
 */
public class ReauthenticationRequiredException extends RuntimeException {

    public ReauthenticationRequiredException() {
        super("Повторно войдите в систему, чтобы подтвердить личность");
    }
}
