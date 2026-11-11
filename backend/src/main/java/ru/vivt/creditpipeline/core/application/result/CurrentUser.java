package ru.vivt.creditpipeline.core.application.result;

import ru.vivt.creditpipeline.core.domain.model.Role;

/** Текущий пользователь после ленивого создания строки {@code users}. */
public record CurrentUser(Long id, String email, Role role) {}
