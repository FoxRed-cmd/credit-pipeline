package ru.vivt.creditpipeline.core.internal.security;

import java.util.UUID;
import ru.vivt.creditpipeline.api.model.Role;

/** Данные из проверенного токена до ленивого создания строки {@code users}. */
public record TokenUser(UUID keycloakId, String email, Role role) {}
