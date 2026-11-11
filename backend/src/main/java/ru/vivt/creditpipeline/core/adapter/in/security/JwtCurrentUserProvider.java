package ru.vivt.creditpipeline.core.adapter.in.security;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.core.api.Roles;
import ru.vivt.creditpipeline.core.application.port.out.CurrentUserProvider;
import ru.vivt.creditpipeline.core.application.result.AuthenticatedUser;
import ru.vivt.creditpipeline.core.domain.model.Role;

/** Адаптер идентичности: читает JWT, который уже проверил Spring Security. */
@Component
public class JwtCurrentUserProvider implements CurrentUserProvider {

    @Override
    public AuthenticatedUser read() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AccessDeniedException("Требуется аутентификация");
        }

        var jwt = jwtAuthentication.getToken();
        String subject = jwt.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new AccessDeniedException("В токене нет subject");
        }
        UUID keycloakId;
        try {
            keycloakId = UUID.fromString(subject);
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException("subject токена не является UUID", exception);
        }

        String email = Objects.requireNonNullElseGet(
                jwt.getClaimAsString("email"),
                () -> Objects.requireNonNullElse(jwt.getClaimAsString("preferred_username"), ""));
        if (email.isBlank()) {
            throw new AccessDeniedException("В токене нет email");
        }
        return new AuthenticatedUser(keycloakId, email, resolveRole(jwt.getClaimAsMap("realm_access")));
    }

    private Role resolveRole(Map<String, Object> realmAccess) {
        Object rolesClaim = realmAccess == null ? null : realmAccess.get("roles");
        if (!(rolesClaim instanceof Collection<?> roles)) {
            throw new AccessDeniedException("В токене нет realm-ролей");
        }
        return Roles.highest(roles)
                .map(role -> Role.valueOf(role.name()))
                .orElseThrow(() -> new AccessDeniedException("В токене нет роли CLIENT, OFFICER или ADMIN"));
    }
}
