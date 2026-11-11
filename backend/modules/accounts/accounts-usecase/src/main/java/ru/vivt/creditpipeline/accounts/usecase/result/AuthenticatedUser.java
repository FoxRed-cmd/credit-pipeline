package ru.vivt.creditpipeline.accounts.usecase.result;

import java.util.UUID;
import ru.vivt.creditpipeline.accounts.api.Role;

/** Данные проверенного токена до ленивого создания строки {@code accounts.users}. */
public record AuthenticatedUser(UUID keycloakId, String email, Role role) {}
