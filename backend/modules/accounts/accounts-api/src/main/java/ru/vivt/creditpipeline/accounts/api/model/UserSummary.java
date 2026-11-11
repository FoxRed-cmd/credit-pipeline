package ru.vivt.creditpipeline.accounts.api.model;

/** Плоская read-модель учётной записи для соседних модулей. */
public record UserSummary(Long id, String email) {}
