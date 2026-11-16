package ru.vivt.creditpipeline.accounts.usecase.result;

/** Итог подтверждения: адрес, который теперь действует и служит логином. */
public record EmailChangeConfirmation(String email) {}
