package ru.vivt.creditpipeline.accounts.usecase.port.out;

import java.util.Optional;
import java.util.UUID;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;

/**
 * Административный справочник Keycloak. Роли и {@code enabled} — источник истины там,
 * поэтому чтение и изменение учётных записей идут через этот порт.
 */
public interface IdentityAdmin {

    /** Страница пользователей; {@code search} ищет по email, имени и фамилии. */
    IdentityUserPage findUsers(String search, int page, int size);

    Optional<IdentityUser> findById(UUID keycloakId);

    void setEnabled(UUID keycloakId, boolean enabled);

    /** Обновляет {@code given_name}/{@code family_name}; остальные поля учётной записи не трогает. */
    void updateNames(UUID keycloakId, String firstName, String lastName);

    /**
     * Меняет e-mail и имя пользователя. При {@code registrationEmailAsUsername} логин — это
     * почта, поэтому без смены {@code username} вход по новому адресу не заработает.
     */
    void changeEmail(UUID keycloakId, String newEmail);

    /** Адрес занят любой другой учётной записью Keycloak (сравнение без учёта регистра). */
    boolean emailTaken(String email);

    /** Заменяет роль CLIENT/OFFICER/ADMIN, не трогая остальные realm-роли. */
    void assignRole(UUID keycloakId, Role role);
}
