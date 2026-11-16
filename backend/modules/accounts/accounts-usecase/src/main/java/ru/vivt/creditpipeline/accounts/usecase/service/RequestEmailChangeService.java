package ru.vivt.creditpipeline.accounts.usecase.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.event.EmailChangeRequestedEvent;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.domain.model.EmailChangePolicy;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;
import ru.vivt.creditpipeline.accounts.domain.service.EmailChangeTokenHasher;
import ru.vivt.creditpipeline.accounts.usecase.command.RequestEmailChangeCommand;
import ru.vivt.creditpipeline.accounts.usecase.port.in.RequestEmailChange;
import ru.vivt.creditpipeline.accounts.usecase.port.out.PendingEmailChangeRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;
import ru.vivt.creditpipeline.accounts.usecase.validation.EmailAddressValidator;
import ru.vivt.creditpipeline.identity.api.port.FreshAuthentication;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

/**
 * Запрос смены почты (ADR 0023): без свежего входа сценарий не начинается, адрес проверяется
 * на формат и занятость, активное ожидание заменяется новым, а письмо со ссылкой уходит в
 * outbox той же транзакцией. До перехода по ссылке действует прежний адрес.
 */
@Service
@Transactional
public class RequestEmailChangeService implements RequestEmailChange {

    private final CurrentUserQuery currentUserQuery;
    private final PendingEmailChangeRepository pendingChanges;
    private final EmailAddressAvailability availability;
    private final EmailChangeTokenHasher hasher;
    private final FreshAuthentication freshAuthentication;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final EmailAddressValidator validator = new EmailAddressValidator();

    public RequestEmailChangeService(
            CurrentUserQuery currentUserQuery,
            PendingEmailChangeRepository pendingChanges,
            EmailAddressAvailability availability,
            EmailChangeTokenHasher hasher,
            FreshAuthentication freshAuthentication,
            ApplicationEventPublisher events,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.pendingChanges = pendingChanges;
        this.availability = availability;
        this.hasher = hasher;
        this.freshAuthentication = freshAuthentication;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public PendingEmailChangeView request(RequestEmailChangeCommand command) {
        CurrentUser user = currentUserQuery.requireCurrentUser();
        if (user.role() != Role.CLIENT) {
            throw new ForbiddenOperationException("Смена почты доступна только клиенту");
        }
        freshAuthentication.requireFresh(user.authenticatedAt());

        String newEmail = EmailAddressValidator.normalize(command.newEmail());
        Map<String, String> errors = validator.validate(newEmail);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
        if (newEmail.equals(user.email())) {
            throw new FieldValidationException(Map.of("newEmail", "Это уже ваш адрес"));
        }
        availability.requireAvailable(newEmail, user.id());

        String token = newToken();
        OffsetDateTime now = OffsetDateTime.now(clock);
        // Прежнее ожидание помечается использованным, а не удаляется: переход по старой ссылке
        // должен объяснять «заменена новым запросом» (410), а не «недействительна» (400).
        pendingChanges.markActiveUsedByUserId(user.id(), now);
        PendingEmailChange saved =
                pendingChanges.save(PendingEmailChange.pending(user.id(), newEmail, hasher.hash(token), now));
        events.publishEvent(new EmailChangeRequestedEvent(user.id(), newEmail, token));
        return PendingEmailChangeView.of(saved);
    }

    /** 256 бит из SecureRandom: токен нельзя угадать, а в базе остаётся только его хеш. */
    private String newToken() {
        byte[] bytes = new byte[EmailChangePolicy.TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
