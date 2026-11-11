package ru.vivt.creditpipeline.accounts.api;

/** Текущий пользователь после ленивого создания строки {@code accounts.users}. */
public record CurrentUser(Long id, String email, Role role) {}
