package ru.vivt.creditpipeline.core;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.api.model.Role;

/**
 * «Кто я»: email и роль из токена Keycloak. Строка {@code users} появится здесь
 * в тикете 03, поэтому {@code id} пока не заполняется.
 */
@Service
public class MeService {

    private static final List<Role> ROLE_PRIORITY = List.of(Role.ADMIN, Role.OFFICER, Role.CLIENT);

    public MeDto currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AccessDeniedException("Требуется аутентификация");
        }

        var jwt = jwtAuthentication.getToken();
        String email = Objects.requireNonNullElseGet(
                jwt.getClaimAsString("email"),
                () -> Objects.requireNonNullElse(jwt.getClaimAsString("preferred_username"), ""));

        return new MeDto().email(email).role(resolveRole(jwt.getClaimAsMap("realm_access")));
    }

    private Role resolveRole(Map<String, Object> realmAccess) {
        Object rolesClaim = realmAccess == null ? null : realmAccess.get("roles");
        if (!(rolesClaim instanceof Collection<?> roles)) {
            throw new AccessDeniedException("В токене нет realm-ролей");
        }
        for (Role role : ROLE_PRIORITY) {
            if (roles.contains(role.name())) {
                return role;
            }
        }
        throw new AccessDeniedException("В токене нет роли CLIENT, OFFICER или ADMIN");
    }
}
