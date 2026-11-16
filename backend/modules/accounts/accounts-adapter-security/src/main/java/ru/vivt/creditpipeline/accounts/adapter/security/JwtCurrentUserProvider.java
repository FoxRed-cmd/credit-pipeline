package ru.vivt.creditpipeline.accounts.adapter.security;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.model.Roles;
import ru.vivt.creditpipeline.accounts.usecase.port.out.CurrentUserProvider;
import ru.vivt.creditpipeline.accounts.usecase.result.AuthenticatedUser;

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
        return new AuthenticatedUser(
                keycloakId,
                email,
                resolveRole(jwt.getClaimAsMap("realm_access")),
                authTime(jwt),
                jwt.getClaimAsString("given_name"),
                jwt.getClaimAsString("family_name"));
    }

    /** Keycloak кладёт {@code auth_time} числом секунд; без него step-up всегда требуется. */
    private static Instant authTime(Jwt jwt) {
        Object claim = jwt.getClaim("auth_time");
        if (claim instanceof Number seconds) {
            return Instant.ofEpochSecond(seconds.longValue());
        }
        if (claim instanceof Instant instant) {
            return instant;
        }
        return null;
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
