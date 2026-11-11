package ru.vivt.creditpipeline.accounts.domain.model;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Учётная запись без JPA: внешний {@code sub} Keycloak и email. */
public record User(Long id, UUID keycloakId, String email, OffsetDateTime createdAt) {}
