package ru.vivt.creditpipeline.core.application.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.core.application.port.out.CurrentUserProvider;
import ru.vivt.creditpipeline.core.application.port.out.UserRepository;
import ru.vivt.creditpipeline.core.application.result.AuthenticatedUser;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.domain.model.User;

/**
 * Общий шаг прикладного слоя: лениво создать строку {@code users} по данным токена
 * и вернуть текущего пользователя. Это не входной порт для web — сценарии вызывают
 * сервис напрямую.
 */
@Service
@Transactional
public class CurrentUserService {

    private final UserRepository users;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public CurrentUserService(UserRepository users, CurrentUserProvider currentUserProvider, Clock clock) {
        this.users = users;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    public CurrentUser requireCurrentUser() {
        AuthenticatedUser tokenUser = currentUserProvider.read();
        User user = users.findByKeycloakId(tokenUser.keycloakId()).orElseGet(() -> {
            users.insertIfAbsent(tokenUser.keycloakId(), tokenUser.email(), OffsetDateTime.now(clock));
            return users.findByKeycloakId(tokenUser.keycloakId())
                    .orElseThrow(() -> new IllegalStateException("Не удалось создать пользователя"));
        });
        String email = syncEmail(user, tokenUser.email());
        return new CurrentUser(user.id(), email, tokenUser.role());
    }

    /** Возвращает email, который в итоге записан в учётку. */
    private String syncEmail(User user, String tokenEmail) {
        if (user.email().equals(tokenEmail)) {
            return user.email();
        }
        boolean takenByAnother = users.findByEmail(tokenEmail)
                .filter(other -> !other.id().equals(user.id()))
                .isPresent();
        if (!takenByAnother) {
            users.updateEmail(user.id(), tokenEmail);
            return tokenEmail;
        }
        return user.email();
    }
}
