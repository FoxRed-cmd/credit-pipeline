package ru.vivt.creditpipeline.clients.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.clients.api.error.ProfileLockedException;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;
import ru.vivt.creditpipeline.clients.usecase.validation.ProfileRequestValidator;

/**
 * Замок профиля (ADR 0022): после ручного решения ФИО, дата рождения и паспорт не меняются,
 * телефон остаётся доступным, а отклонённая попытка ничего не сохраняет.
 */
class UpdateMyProfileServiceTest {

    private static final long USER_ID = 7L;
    private static final long CLIENT_ID = 42L;
    private static final OffsetDateTime LOCKED_AT = OffsetDateTime.parse("2026-01-15T10:00:00Z");

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-16T09:00:00Z"), ZoneOffset.UTC);

    private final InMemoryClients clients = new InMemoryClients();
    private final UpdateMyProfileService service =
            new UpdateMyProfileService(new FixedCurrentUser(USER_ID), clients, new ProfileRequestValidator(CLOCK));

    @Test
    void lockedProfileRejectsPassportChangeWithoutSavingAnything() {
        Client locked = lockedClient();
        clients.put(locked);

        assertThatThrownBy(() -> service.updateProfile(
                        command("Блинов", "Кирилл", "Дмитриевич", "1998-04-12", "+79001234567", "1234", "777777")))
                .isInstanceOf(ProfileLockedException.class);

        assertThat(clients.saves).isEmpty();
        assertThat(clients.findById(CLIENT_ID).orElseThrow())
                .usingRecursiveComparison()
                .isEqualTo(locked);
    }

    @Test
    void lockedProfileRejectsNameAndBirthDateChanges() {
        clients.put(lockedClient());

        assertThatThrownBy(() -> service.updateProfile(
                        command("Фёдоров", "Кирилл", "Дмитриевич", "1998-04-12", "+79001234567", "1234", "123456")))
                .isInstanceOf(ProfileLockedException.class);
        assertThatThrownBy(() -> service.updateProfile(
                        command("Блинов", "Кирилл", "Сергеевич", "1998-04-12", "+79001234567", "1234", "123456")))
                .isInstanceOf(ProfileLockedException.class);
        assertThatThrownBy(() -> service.updateProfile(
                        command("Блинов", "Кирилл", "Дмитриевич", "1990-01-01", "+79001234567", "1234", "123456")))
                .isInstanceOf(ProfileLockedException.class);

        assertThat(clients.saves).isEmpty();
    }

    @Test
    void lockedProfileStillChangesPhoneAndKeepsLockedFields() {
        clients.put(lockedClient());

        Client saved = service.updateProfile(
                command("Блинов", "Кирилл", "Дмитриевич", "1998-04-12", "+79007654321", "1234", "123456"));

        assertThat(saved.phone()).isEqualTo("+79007654321");
        assertThat(saved.lastName()).isEqualTo("Блинов");
        assertThat(saved.birthDate()).isEqualTo(LocalDate.of(1998, 4, 12));
        assertThat(saved.passportNumber()).isEqualTo("123456");
        assertThat(saved.profileLockedAt()).isEqualTo(LOCKED_AT);
        assertThat(saved.documentsVerifiedAt()).isNull();
    }

    @Test
    void unlockedProfileChangesPassport() {
        clients.put(client(null));

        Client saved = service.updateProfile(
                command("Блинов", "Кирилл", "Дмитриевич", "1998-04-12", "+79001234567", "1234", "777777"));

        assertThat(saved.passportNumber()).isEqualTo("777777");
        assertThat(saved.profileLockedAt()).isNull();
    }

    private static Client lockedClient() {
        return client(LOCKED_AT);
    }

    private static Client client(OffsetDateTime lockedAt) {
        return new Client(
                CLIENT_ID,
                USER_ID,
                "Блинов",
                "Кирилл",
                "Дмитриевич",
                LocalDate.of(1998, 4, 12),
                "+79001234567",
                "1234",
                "123456",
                null,
                null,
                lockedAt);
    }

    private static UpdateClientProfileCommand command(
            String lastName,
            String firstName,
            String middleName,
            String birthDate,
            String phone,
            String passportSeries,
            String passportNumber) {
        return new UpdateClientProfileCommand(
                lastName, firstName, middleName, LocalDate.parse(birthDate), phone, passportSeries, passportNumber);
    }

    private record FixedCurrentUser(long id) implements CurrentUserQuery {

        @Override
        public CurrentUser requireCurrentUser() {
            return new CurrentUser(id, "client@example.com", Role.CLIENT, Instant.parse("2026-11-16T08:00:00Z"));
        }
    }

    private static final class InMemoryClients implements ClientRepository {

        private final Map<Long, Client> storage = new HashMap<>();
        private final List<Client> saves = new ArrayList<>();

        private void put(Client client) {
            storage.put(client.id(), client);
        }

        @Override
        public Optional<Client> findByUserId(Long userId) {
            return storage.values().stream()
                    .filter(client -> client.userId().equals(userId))
                    .findFirst();
        }

        @Override
        public Optional<Client> findById(Long clientId) {
            return Optional.ofNullable(storage.get(clientId));
        }

        @Override
        public Optional<Client> findByPassport(String series, String number) {
            return Optional.empty();
        }

        @Override
        public List<Client> findAllByIds(Collection<Long> clientIds) {
            return storage.values().stream()
                    .filter(client -> clientIds.contains(client.id()))
                    .toList();
        }

        @Override
        public List<Client> findByLastNameContaining(String fragment) {
            return List.of();
        }

        @Override
        public Client save(Client client) {
            saves.add(client);
            storage.put(client.id(), client);
            return client;
        }
    }
}
