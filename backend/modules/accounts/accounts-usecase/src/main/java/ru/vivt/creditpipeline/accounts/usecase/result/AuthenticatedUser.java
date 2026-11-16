package ru.vivt.creditpipeline.accounts.usecase.result;

import java.time.Instant;
import java.util.UUID;
import ru.vivt.creditpipeline.accounts.api.model.Role;

/**
 * Данные проверенного токена до ленивого создания строки {@code accounts.users}.
 * Имя и фамилия — claims Keycloak; профиль клиента может с ними расходиться.
 */
public record AuthenticatedUser(
        UUID keycloakId, String email, Role role, Instant authenticatedAt, String givenName, String familyName) {}
