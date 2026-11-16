package ru.vivt.creditpipeline.clients.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.command.UpdateClientProfileCommand;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;
import ru.vivt.creditpipeline.clients.usecase.validation.ProfileRequestValidator;

/** Сохранение профиля: база канонична, имя после сохранения уходит в Keycloak. */
class UpdateMyProfileServiceTest {

    private static final long USER_ID = 1L;
    private static final UUID KEYCLOAK_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-01T10:00:00Z"), ZoneOffset.UTC);

    private final InMemoryClients clients = new InMemoryClients();
    private final RecordingIdentityNames identityNames = new RecordingIdentityNames();
    private final CurrentUserQuery currentUser =
            () -> new CurrentUser(USER_ID, KEYCLOAK_ID, "client@example.com", Role.CLIENT, "Мария", "Петрова", null);
    private final UpdateMyProfileService service =
            new UpdateMyProfileService(currentUser, clients, new ProfileRequestValidator(CLOCK), identityNames);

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

    private static UpdateClientProfileCommand command(String lastName, String firstName, String passportNumber) {
        return new UpdateClientProfileCommand(
                lastName, firstName, null, LocalDate.of(1998, 4, 12), "+79001234567", "1234", passportNumber);
    }

    private record Synced(UUID keycloakId, String firstName, String lastName) {}

    private static final class RecordingIdentityNames implements IdentityNameSync {

        private final List<Synced> synced = new ArrayList<>();

        @Override
        public void sync(UUID keycloakId, String firstName, String lastName) {
            synced.add(new Synced(keycloakId, firstName, lastName));
        }
    }

    private static final class InMemoryClients implements ClientRepository {

        private final Map<Long, Client> storage = new HashMap<>();
        private long sequence;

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
                            client.documentsVerifiedAt())
                    : client;
            storage.put(stored.id(), stored);
            return stored;
        }
    }
}
