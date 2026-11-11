package ru.vivt.creditpipeline.core.internal.security;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.api.model.Role;
import ru.vivt.creditpipeline.core.api.Roles;

/** Читает идентичность из JWT, который уже проверил Spring Security. */
@Component
public class JwtUserReader {

    public TokenUser read() {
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

        return new TokenUser(keycloakId, email, resolveRole(jwt.getClaimAsMap("realm_access")));
    }

    private Role resolveRole(Map<String, Object> realmAccess) {
        Object rolesClaim = realmAccess == null ? null : realmAccess.get("roles");
        if (!(rolesClaim instanceof Collection<?> roles)) {
            throw new AccessDeniedException("В токене нет realm-ролей");
        }
        return Roles.highest(roles)
                .orElseThrow(() -> new AccessDeniedException("В токене нет роли CLIENT, OFFICER или ADMIN"));
    }
}
