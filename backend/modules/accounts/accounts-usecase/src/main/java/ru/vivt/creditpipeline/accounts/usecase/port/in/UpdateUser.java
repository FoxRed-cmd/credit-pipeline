package ru.vivt.creditpipeline.accounts.usecase.port.in;

import ru.vivt.creditpipeline.accounts.usecase.command.UpdateUserCommand;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUser;

/** Входной порт админки: включить/выключить учётную запись и сменить роль. */
public interface UpdateUser {

    AdminUser update(long userId, UpdateUserCommand command);
}
