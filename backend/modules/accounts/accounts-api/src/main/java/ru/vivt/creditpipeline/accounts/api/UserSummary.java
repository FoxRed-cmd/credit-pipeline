package ru.vivt.creditpipeline.accounts.api;

/** Плоская read-модель учётной записи для соседних модулей. */
public record UserSummary(Long id, String email) {}
