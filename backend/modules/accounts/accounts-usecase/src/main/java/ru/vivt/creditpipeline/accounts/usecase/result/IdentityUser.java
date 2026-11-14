package ru.vivt.creditpipeline.accounts.usecase.result;

import java.time.OffsetDateTime;
import java.util.UUID;
import ru.vivt.creditpipeline.accounts.api.model.Role;

/**
 * Учётная запись такой, как её видит Keycloak: роль и признак «включена» живут только там.
 * {@code createdAt} — время создания учётной записи в Keycloak, а не первого входа.
 */
public record IdentityUser(
        UUID id,
        String username,
        String email,
        String firstName,
        String lastName,
        boolean enabled,
        Role role,
        OffsetDateTime createdAt,
        boolean serviceAccount) {

    public IdentityUser(
            UUID id,
            String username,
            String email,
            String firstName,
            String lastName,
            boolean enabled,
            Role role,
            OffsetDateTime createdAt) {
        this(id, username, email, firstName, lastName, enabled, role, createdAt, false);
    }

    /** Имя из Keycloak; пусто, если администратор его не заполнил. */
    public String fullName() {
        String name = (firstName == null ? "" : firstName.trim()) + " " + (lastName == null ? "" : lastName.trim());
        return name.isBlank() ? null : name.trim();
    }
}
