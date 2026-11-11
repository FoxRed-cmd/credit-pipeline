package ru.vivt.creditpipeline.core.application.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.core.application.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.core.application.port.in.MeUseCase;
import ru.vivt.creditpipeline.core.application.port.out.ClientRepository;
import ru.vivt.creditpipeline.core.application.port.out.CurrentUserProvider;
import ru.vivt.creditpipeline.core.application.port.out.EmployeeRepository;
import ru.vivt.creditpipeline.core.application.port.out.UserRepository;
import ru.vivt.creditpipeline.core.application.result.AuthenticatedUser;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.application.result.MeView;
import ru.vivt.creditpipeline.core.application.validation.ProfileRequestValidator;
import ru.vivt.creditpipeline.core.domain.model.Client;
import ru.vivt.creditpipeline.core.domain.model.Role;
import ru.vivt.creditpipeline.core.domain.model.User;
import ru.vivt.creditpipeline.core.error.FieldValidationException;

@Service
@Transactional
public class MeService implements MeUseCase {

    private final UserRepository users;
    private final ClientRepository clients;
    private final EmployeeRepository employees;
    private final CurrentUserProvider currentUserProvider;
    private final ProfileRequestValidator validator;
    private final Clock clock;

    public MeService(
            UserRepository users,
            ClientRepository clients,
            EmployeeRepository employees,
            CurrentUserProvider currentUserProvider,
            ProfileRequestValidator validator,
            Clock clock) {
        this.users = users;
        this.clients = clients;
        this.employees = employees;
        this.currentUserProvider = currentUserProvider;
        this.validator = validator;
        this.clock = clock;
    }

    @Override
    public MeView currentUser() {
        CurrentUser account = requireCurrentUser();
        Client client = account.role() == Role.CLIENT
                ? clients.findByUserId(account.id()).orElse(null)
                : null;
        var employee = account.role() == Role.CLIENT
                ? null
                : employees.findByUserId(account.id()).orElse(null);
        return new MeView(account, client, employee);
    }

    @Override
    public Client updateProfile(UpdateClientProfileCommand command) {
        CurrentUser account = requireCurrentUser();
        if (account.role() != Role.CLIENT) {
            throw new AccessDeniedException("Профиль клиента доступен только роли CLIENT");
        }

        Map<String, String> errors = validator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        UpdateClientProfileCommand normalized = normalized(command);
        Client current = clients.findByUserId(account.id()).orElse(null);
        assertPassportIsFree(normalized, current);

        Client candidate = current == null
                ? new Client(
                        null,
                        null,
                        normalized.lastName(),
                        normalized.firstName(),
                        normalized.middleName(),
                        normalized.birthDate(),
                        normalized.phone(),
                        normalized.passportSeries(),
                        normalized.passportNumber(),
                        null)
                : current.withProfile(
                        normalized.lastName(),
                        normalized.firstName(),
                        normalized.middleName(),
                        normalized.birthDate(),
                        normalized.phone(),
                        normalized.passportSeries(),
                        normalized.passportNumber());
        return clients.save(candidate, account.id());
    }

    @Override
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

    private void assertPassportIsFree(UpdateClientProfileCommand command, Client current) {
        clients.findByPassport(command.passportSeries(), command.passportNumber())
                .filter(other -> current == null || !other.id().equals(current.id()))
                .ifPresent(other -> {
                    throw new FieldValidationException(
                            Map.of("passportNumber", "Паспорт уже привязан к другому профилю"));
                });
    }

    private static UpdateClientProfileCommand normalized(UpdateClientProfileCommand command) {
        return new UpdateClientProfileCommand(
                command.lastName().trim(),
                command.firstName().trim(),
                blankToNull(command.middleName()),
                command.birthDate(),
                command.phone().trim(),
                command.passportSeries().trim(),
                command.passportNumber().trim());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
