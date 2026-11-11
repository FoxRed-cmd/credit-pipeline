package ru.vivt.creditpipeline.core.api;

import ru.vivt.creditpipeline.api.model.Role;

/**
 * Текущий пользователь после ленивого создания строки {@code users}.
 *
 * @param id    идентификатор {@code users.id}
 * @param email email из токена Keycloak
 * @param role  роль из {@code realm_access.roles}
 */
public record UserAccount(Long id, String email, Role role) {}
