package ru.vivt.creditpipeline.accounts.api.model;

import java.time.Instant;

/** Текущий пользователь после ленивого создания строки {@code accounts.users}. */
public record CurrentUser(Long id, String email, Role role, Instant authenticatedAt) {}
