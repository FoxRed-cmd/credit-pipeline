package ru.vivt.creditpipeline.clients.usecase.service;

import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.api.port.IdentityNameSync;
import ru.vivt.creditpipeline.clients.api.error.ProfileLockedException;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.clients.usecase.port.in.UpdateMyProfile;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;
import ru.vivt.creditpipeline.clients.usecase.validation.ProfileRequestValidator;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

@Service
@Transactional
public class UpdateMyProfileService implements UpdateMyProfile {

    private final CurrentUserQuery currentUserQuery;
    private final ClientRepository clients;
    private final ProfileRequestValidator validator;
    private final IdentityNameSync identityNames;

    public UpdateMyProfileService(
            CurrentUserQuery currentUserQuery,
            ClientRepository clients,
            ProfileRequestValidator validator,
            IdentityNameSync identityNames) {
        this.currentUserQuery = currentUserQuery;
        this.clients = clients;
        this.validator = validator;
        this.identityNames = identityNames;
    }

    @Override
    public Client updateProfile(UpdateClientProfileCommand command) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        if (account.role() != Role.CLIENT) {
            throw new ForbiddenOperationException("Профиль клиента доступен только роли CLIENT");
        }

        Map<String, String> errors = validator.validate(command);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        UpdateClientProfileCommand normalized = normalized(command);
        Client current = clients.findByUserId(account.id()).orElse(null);
        assertLockedFieldsUnchanged(normalized, current);
        assertPassportIsFree(normalized, current);

        Client candidate = current == null
                ? new Client(
                        null,
                        account.id(),
                        normalized.lastName(),
                        normalized.firstName(),
                        normalized.middleName(),
                        normalized.birthDate(),
                        normalized.phone(),
                        normalized.passportSeries(),
                        normalized.passportNumber(),
                        null,
                        null,
                        null)
                : current.withProfile(
                        normalized.lastName(),
                        normalized.firstName(),
                        normalized.middleName(),
                        normalized.birthDate(),
                        normalized.phone(),
                        normalized.passportSeries(),
                        normalized.passportNumber());
        Client saved = clients.save(candidate);
        // Keycloak догоняет имя профиля best-effort: сбой Admin API не отменяет сохранение.
        identityNames.sync(account.keycloakId(), saved.firstName(), saved.lastName());
        return saved;
    }

    /**
     * Замок профиля (ADR 0022): после первого ручного решения специалиста ФИО, дата рождения
     * и паспорт не меняются. Телефон остаётся доступным. Для профилей, проверенных до появления
     * отдельной отметки, замок выводится из проверки документов. Проверка идёт до любых записей,
     * поэтому отклонённая попытка не портит профиль.
     */
    private static void assertLockedFieldsUnchanged(UpdateClientProfileCommand command, Client current) {
        if (current == null || !current.profileLocked()) {
            return;
        }
        boolean changed = !Objects.equals(current.lastName(), command.lastName())
                || !Objects.equals(current.firstName(), command.firstName())
                || !Objects.equals(current.middleName(), command.middleName())
                || !Objects.equals(current.birthDate(), command.birthDate())
                || !Objects.equals(current.passportSeries(), command.passportSeries())
                || !Objects.equals(current.passportNumber(), command.passportNumber());
        if (changed) {
            throw new ProfileLockedException();
        }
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
