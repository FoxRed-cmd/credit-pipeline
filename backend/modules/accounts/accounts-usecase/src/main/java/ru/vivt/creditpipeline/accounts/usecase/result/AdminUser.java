package ru.vivt.creditpipeline.accounts.usecase.result;

import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.accounts.api.model.Role;

/** Строка админского справочника: локальный id, роль и статус из Keycloak. */
public record AdminUser(Long id, String email, Role role, boolean enabled, String fullName, OffsetDateTime createdAt) {}
