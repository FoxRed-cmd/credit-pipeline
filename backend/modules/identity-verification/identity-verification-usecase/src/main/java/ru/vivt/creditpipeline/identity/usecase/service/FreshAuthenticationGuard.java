package ru.vivt.creditpipeline.identity.usecase.service;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.identity.api.error.ReauthenticationRequiredException;
import ru.vivt.creditpipeline.identity.api.port.FreshAuthentication;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerificationPolicy;

/**
 * Единственная реализация правила «вход не старше пяти минут»: его используют запуск
 * подтверждения личности и смена почты, поэтому срок меняется в одном месте.
 */
@Service
public class FreshAuthenticationGuard implements FreshAuthentication {

    private final Clock clock;

    public FreshAuthenticationGuard(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void requireFresh(Instant authenticatedAt) {
        Instant now = Instant.now(clock);
        if (authenticatedAt == null
                || authenticatedAt
                        .plus(IdentityVerificationPolicy.AUTH_TIME_MAX_AGE)
                        .isBefore(now)) {
            throw new ReauthenticationRequiredException();
        }
    }
}
