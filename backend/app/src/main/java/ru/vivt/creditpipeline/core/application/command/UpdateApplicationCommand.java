package ru.vivt.creditpipeline.core.application.command;

/** Новые условия черновика. */
public record UpdateApplicationCommand(Double amount, Integer termMonths, String purpose) {}
