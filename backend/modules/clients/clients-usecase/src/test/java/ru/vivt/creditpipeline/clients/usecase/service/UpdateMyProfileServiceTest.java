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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.api.port.IdentityNameSync;
import ru.vivt.creditpipeline.clients.api.error.ProfileLockedException;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;
import ru.vivt.creditpipeline.clients.usecase.validation.ProfileRequestValidator;

/**
 * Сохранение профиля: база канонична, имя после сохранения уходит в Keycloak (ADR 0021), а замок
 * профиля (ADR 0022) не пускает изменения ФИО, даты рождения и паспорта до любых записей.
 */
class UpdateMyProfileServiceTest {

    private static final long USER_ID = 7L;
    private static final long CLIENT_ID = 42L;
    private static final UUID KEYCLOAK_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final OffsetDateTime LOCKED_AT = OffsetDateTime.parse("2026-01-15T10:00:00Z");

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-16T09:00:00Z"), ZoneOffset.UTC);

    private final InMemoryClients clients = new InMemoryClients();
    private final RecordingIdentityNames identityNames = new RecordingIdentityNames();
    private final UpdateMyProfileService service = new UpdateMyProfileService(
            new FixedCurrentUser(USER_ID), clients, new ProfileRequestValidator(CLOCK), identityNames);

    @Test
    void savingProfileCreatesItAndSendsNameToKeycloak() {
        Client saved = service.updateProfile(command("Иванов", "Иван", "123456"));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.fullName()).isEqualTo("Иванов Иван");
        assertThat(clients.findByUserId(USER_ID)).isPresent();
        assertThat(identityNames.synced).containsExactly(new Synced(KEYCLOAK_ID, "Иван", "Иванов"));
    }

    @Test
    void repeatedSaveUpdatesTheSameProfileAndSyncsTheNewName() {
        service.updateProfile(command("Иванов", "Иван", "123456"));
        Client changed = service.updateProfile(command("Иванов", "Пётр", "123456"));

        assertThat(clients.storage).hasSize(1);
        assertThat(changed.firstName()).isEqualTo("Пётр");
        assertThat(identityNames.synced).last().isEqualTo(new Synced(KEYCLOAK_ID, "Пётр", "Иванов"));
    }

    @Test
    void lockedProfileRejectsPassportChangeWithoutSavingAnything() {
        Client locked = lockedClient();
        clients.put(locked);

        assertThatThrownBy(() -> service.updateProfile(
                        command("Блинов", "Кирилл", "Дмитриевич", "1998-04-12", "+79001234567", "1234", "777777")))
                .isInstanceOf(ProfileLockedException.class);

        assertThat(clients.saves).isEmpty();
        assertThat(identityNames.synced)
                .as("отклонённое изменение ФИО не трогает учётную запись Keycloak")
                .isEmpty();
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
        assertThat(identityNames.synced).isEmpty();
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
        assertThat(identityNames.synced)
                .as("имя не менялось, повторная отправка того же имени безвредна")
                .containsExactly(new Synced(KEYCLOAK_ID, "Кирилл", "Блинов"));
    }

    @Test
    void profileVerifiedBeforeTheLockColumnStillRejectsPassportChange() {
        clients.put(client(null, LOCKED_AT));

        assertThatThrownBy(() -> service.updateProfile(
                        command("Блинов", "Кирилл", "Дмитриевич", "1998-04-12", "+79001234567", "1234", "777777")))
                .isInstanceOf(ProfileLockedException.class);

        assertThat(clients.saves).isEmpty();
        assertThat(identityNames.synced).isEmpty();
    }

    @Test
    void profileVerifiedBeforeTheLockColumnStillChangesPhone() {
        clients.put(client(null, LOCKED_AT));

        Client saved = service.updateProfile(
                command("Блинов", "Кирилл", "Дмитриевич", "1998-04-12", "+79007654321", "1234", "123456"));

        assertThat(saved.phone()).isEqualTo("+79007654321");
        assertThat(saved.profileLockedAt()).isNull();
        assertThat(saved.documentsVerifiedAt()).isEqualTo(LOCKED_AT);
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
        return client(lockedAt, null);
    }

    private static Client client(OffsetDateTime lockedAt, OffsetDateTime verifiedAt) {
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
                verifiedAt,
                null,
                lockedAt);
    }

    private static UpdateClientProfileCommand command(String lastName, String firstName, String passportNumber) {
        return new UpdateClientProfileCommand(
                lastName, firstName, null, LocalDate.of(1998, 4, 12), "+79001234567", "1234", passportNumber);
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

    private record Synced(UUID keycloakId, String firstName, String lastName) {}

    private record FixedCurrentUser(long id) implements CurrentUserQuery {

        @Override
        public CurrentUser requireCurrentUser() {
            return new CurrentUser(
                    id,
                    KEYCLOAK_ID,
                    "client@example.com",
                    Role.CLIENT,
                    "Мария",
                    "Петрова",
                    Instant.parse("2026-11-16T08:00:00Z"));
        }
    }

    private static final class RecordingIdentityNames implements IdentityNameSync {

        private final List<Synced> synced = new ArrayList<>();

        @Override
        public void sync(UUID keycloakId, String firstName, String lastName) {
            synced.add(new Synced(keycloakId, firstName, lastName));
        }
    }

    private static final class InMemoryClients implements ClientRepository {

        private final Map<Long, Client> storage = new HashMap<>();
        private final List<Client> saves = new ArrayList<>();
        private long sequence;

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
            return storage.values().stream()
                    .filter(client -> client.passportSeries().equals(series)
                            && client.passportNumber().equals(number))
                    .findFirst();
        }

        @Override
        public List<Client> findAllByIds(Collection<Long> clientIds) {
            return clientIds.stream()
                    .map(storage::get)
                    .filter(client -> client != null)
                    .toList();
        }

        @Override
        public List<Client> findByLastNameContaining(String fragment) {
            String needle = fragment.toLowerCase();
            return storage.values().stream()
                    .filter(client -> client.lastName().toLowerCase().contains(needle))
                    .toList();
        }

        @Override
        public Client save(Client client) {
            saves.add(client);
            Client stored = client.id() == null
                    ? new Client(
                            ++sequence,
                            client.userId(),
                            client.lastName(),
                            client.firstName(),
                            client.middleName(),
                            client.birthDate(),
                            client.phone(),
                            client.passportSeries(),
                            client.passportNumber(),
                            client.documentsVerifiedAt(),
                            client.documentsChangedAt(),
                            client.profileLockedAt())
                    : client;
            storage.put(stored.id(), stored);
            return stored;
        }
    }
}
