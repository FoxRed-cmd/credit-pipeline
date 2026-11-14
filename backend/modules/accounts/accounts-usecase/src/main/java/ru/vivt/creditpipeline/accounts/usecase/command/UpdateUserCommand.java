package ru.vivt.creditpipeline.accounts.usecase.command;

import ru.vivt.creditpipeline.accounts.api.model.Role;

/** Изменение учётной записи: {@code null} означает «не менять это поле». */
public record UpdateUserCommand(Boolean enabled, Role role) {

    public boolean empty() {
        return enabled == null && role == null;
    }
}
