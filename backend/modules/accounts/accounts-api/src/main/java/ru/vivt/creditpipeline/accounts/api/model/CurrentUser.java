package ru.vivt.creditpipeline.accounts.api.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Текущий пользователь после ленивого создания строки {@code accounts.users}.
 * {@code givenName}/{@code familyName} — claims токена (могут отсутствовать): по ним {@code /me}
 * замечает расхождение с профилем клиента и чинит его в Keycloak.
 */
public record CurrentUser(
        Long id,
        UUID keycloakId,
        String email,
        Role role,
        String givenName,
        String familyName,
        Instant authenticatedAt) {}
