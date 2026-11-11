package ru.vivt.creditpipeline.applications.usecase.command;

/** Новые условия черновика. */
public record UpdateApplicationCommand(Double amount, Integer termMonths, String purpose) {}
