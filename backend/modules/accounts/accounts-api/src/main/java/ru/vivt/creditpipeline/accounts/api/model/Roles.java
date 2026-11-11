package ru.vivt.creditpipeline.accounts.api.model;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Единственное место, где решается, какая роль действует, если в токене их несколько.
 *
 * <p>И {@code /me}, и Spring Security берут роль отсюда: иначе пользователь с ролями
 * {@code CLIENT} и {@code ADMIN} проходил бы {@code hasRole('CLIENT')}, а сервис считал бы
 * его администратором. Работает со строковыми именами realm-ролей и не зависит от
 * сгенерированного контракта.
 */
public final class Roles {

    private static final List<Role> PRIORITY = List.of(Role.ADMIN, Role.OFFICER, Role.CLIENT);

    public static Optional<Role> highest(Collection<?> roles) {
        for (Role role : PRIORITY) {
            if (roles.contains(role.name())) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }

    private Roles() {}
}
