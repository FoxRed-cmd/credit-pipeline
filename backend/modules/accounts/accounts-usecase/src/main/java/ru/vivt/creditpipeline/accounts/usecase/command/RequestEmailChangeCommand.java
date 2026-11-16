package ru.vivt.creditpipeline.accounts.usecase.command;

/** Новый адрес почты из формы «Изменить почту». */
public record RequestEmailChangeCommand(String newEmail) {}
