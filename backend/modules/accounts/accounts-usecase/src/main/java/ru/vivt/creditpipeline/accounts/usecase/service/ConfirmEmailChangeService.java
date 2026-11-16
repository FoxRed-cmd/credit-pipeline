package ru.vivt.creditpipeline.accounts.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.error.AccountNotFoundException;
import ru.vivt.creditpipeline.accounts.api.error.EmailAlreadyTakenException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenExpiredException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenInvalidException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenUsedException;
import ru.vivt.creditpipeline.accounts.api.event.EmailChangedEvent;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.domain.service.EmailChangeTokenHasher;
import ru.vivt.creditpipeline.accounts.usecase.port.in.ConfirmEmailChange;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.port.out.PendingEmailChangeRepository;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.EmailChangeConfirmation;

/**
 * Подтверждение нового адреса по ссылке из письма (ADR 0023): без входа, одноразово, с
 * повторной проверкой занятости. Сначала обновляется зеркало {@code accounts.users} — если
 * адрес успели занять, транзакция откатится до обращения к Keycloak. Затем Keycloak меняет
 * e-mail и имя пользователя (логин = почта), а на прежний адрес уходит письмо «почта
 * изменена». Сессии не отзываются: новый адрес появится в токене при следующем обновлении.
 */
@Service
@Transactional
public class ConfirmEmailChangeService implements ConfirmEmailChange {

    private final PendingEmailChangeRepository pendingChanges;
    private final UserRepository users;
    private final IdentityAdmin identityAdmin;
    private final EmailAddressAvailability availability;
    private final EmailChangeTokenHasher hasher;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ConfirmEmailChangeService(
            PendingEmailChangeRepository pendingChanges,
            UserRepository users,
            IdentityAdmin identityAdmin,
            EmailAddressAvailability availability,
            EmailChangeTokenHasher hasher,
            ApplicationEventPublisher events,
            Clock clock) {
        this.pendingChanges = pendingChanges;
        this.users = users;
        this.identityAdmin = identityAdmin;
        this.availability = availability;
        this.hasher = hasher;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public EmailChangeConfirmation confirm(String token) {
        PendingEmailChange change = pendingChanges
                .findByTokenHash(hasher.hash(requireToken(token)))
                .orElseThrow(EmailChangeTokenInvalidException::new);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (change.isUsed()) {
            throw new EmailChangeTokenUsedException();
        }
        if (change.isExpired(now)) {
            throw new EmailChangeTokenExpiredException();
        }
        User user = users.findById(change.userId()).orElseThrow(AccountNotFoundException::new);
        availability.requireAvailable(change.newEmail(), user.id());
        try {
            users.updateEmail(user.id(), change.newEmail());
        } catch (DataIntegrityViolationException conflict) {
            // Гонка на моменте подтверждения: адрес заняли между проверкой и записью.
            throw new EmailAlreadyTakenException();
        }
        identityAdmin.changeEmail(user.keycloakId(), change.newEmail());
        pendingChanges.markUsed(change.id(), now);
        events.publishEvent(new EmailChangedEvent(user.id(), user.email(), change.newEmail()));
        return new EmailChangeConfirmation(change.newEmail());
    }

    private static String requireToken(String token) {
        if (token == null || token.isBlank()) {
            throw new EmailChangeTokenInvalidException();
        }
        return token.trim();
    }
}
