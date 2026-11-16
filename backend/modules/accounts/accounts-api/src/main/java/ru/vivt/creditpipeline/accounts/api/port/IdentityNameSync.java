package ru.vivt.creditpipeline.accounts.api.port;

import java.util.UUID;

/**
 * Догоняет имя учётной записи Keycloak именем из профиля банка. Вызывается после сохранения
 * профиля клиента и при чтении {@code /me}, если claims расходятся с профилем.
 * Best-effort: недоступность Keycloak не пробрасывается вызывающему.
 */
public interface IdentityNameSync {

    void sync(UUID keycloakId, String firstName, String lastName);
}
