package ru.vivt.creditpipeline.core.application.result;

import java.util.UUID;
import ru.vivt.creditpipeline.core.domain.model.Role;

/** Данные проверенного токена до ленивого создания строки {@code users}. */
public record AuthenticatedUser(UUID keycloakId, String email, Role role) {}
