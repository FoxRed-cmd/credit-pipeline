package ru.vivt.creditpipeline.accounts.usecase.service;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.usecase.port.out.CurrentUserProvider;
import ru.vivt.creditpipeline.accounts.usecase.port.out.PendingEmailChangeRepository;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.AuthenticatedUser;

/**
 * Общий шаг сценариев: лениво создать строку {@code accounts.users} по данным токена
 * и вернуть текущего пользователя. Это не входной порт для web — сценарии модулей
 * вызывают сервис через {@link CurrentUserQuery}.
 */
@Service
@Transactional
public class CurrentUserService implements CurrentUserQuery {

    private final UserRepository users;
    private final PendingEmailChangeRepository pendingEmailChanges;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public CurrentUserService(
            UserRepository users,
            PendingEmailChangeRepository pendingEmailChanges,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.users = users;
        this.pendingEmailChanges = pendingEmailChanges;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    public CurrentUser requireCurrentUser() {
        AuthenticatedUser tokenUser = currentUserProvider.read();
        User user = users.findByKeycloakId(tokenUser.keycloakId())
                .orElseGet(() ->
                        users.insertIfAbsent(tokenUser.keycloakId(), tokenUser.email(), OffsetDateTime.now(clock)));
        String email = syncEmail(user, tokenUser.email(), tokenUser.authenticatedAt());
        return new CurrentUser(
                user.id(),
                tokenUser.keycloakId(),
                email,
                tokenUser.role(),
                tokenUser.givenName(),
                tokenUser.familyName(),
                tokenUser.authenticatedAt());
    }

    /** Возвращает email, который в итоге записан в учётку. */
    private String syncEmail(User user, String tokenEmail, Instant authenticatedAt) {
        if (user.email().equals(tokenEmail)) {
            return user.email();
        }
        boolean takenByAnother = users.findByEmail(tokenEmail)
                .filter(other -> !other.id().equals(user.id()))
                .isPresent();
        if (takenByAnother) {
            return user.email();
        }
        // ADR 0023: после подтверждения смены почты база опережает старый токен, и /me не
        // должен откатывать адрес назад. Токен, выданный после подтверждения, снова главнее.
        if (confirmedAfter(user.id(), authenticatedAt)) {
            return user.email();
        }
        users.updateEmail(user.id(), tokenEmail);
        return tokenEmail;
    }

    private boolean confirmedAfter(Long userId, Instant authenticatedAt) {
        OffsetDateTime confirmedAt = pendingEmailChanges.findLatestUsedAt(userId);
        if (confirmedAt == null) {
            return false;
        }
        return authenticatedAt == null || confirmedAt.toInstant().isAfter(authenticatedAt);
    }
}
