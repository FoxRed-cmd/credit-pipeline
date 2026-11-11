package ru.vivt.creditpipeline.core.application.command;

/** Условия новой заявки, уже отвязанные от web-DTO. */
public record CreateApplicationCommand(Double amount, Integer termMonths, String purpose) {}
