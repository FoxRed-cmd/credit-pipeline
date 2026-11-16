package ru.vivt.creditpipeline.clients.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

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
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;

/** Справочник клиентов: email обогащается из accounts-api, паспорт маскируется. */
class ClientDirectoryServiceTest {

    private final InMemoryClients clients = new InMemoryClients();
    private final RecordingUsers users = new RecordingUsers();
    private final ClientDirectoryService directory = new ClientDirectoryService(
            clients, users, Clock.fixed(Instant.parse("2026-11-16T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void batchLookupEnrichesEmailsWithOneUserQueryAndMasksPassports() {
        clients.put(client(10L, 1L, "Иванов", "123456"));
        clients.put(client(11L, 2L, "Петров", "654321"));
        users.put(1L, "ivanov@example.com");
        users.put(2L, "petrov@example.com");

        Map<Long, ClientProfile> profiles = directory.findAllByIds(List.of(10L, 11L));

        assertThat(profiles).containsOnlyKeys(10L, 11L);
        assertThat(profiles.get(10L).email()).isEqualTo("ivanov@example.com");
        assertThat(profiles.get(10L).passportMasked()).isEqualTo("**** 123456");
        assertThat(profiles.get(11L).email()).isEqualTo("petrov@example.com");
        assertThat(users.batchCalls).isEqualTo(1);
        assertThat(users.singleCalls).isZero();
    }

    @Test
    void singleLookupAddsEmailAndMaskedPassport() {
        clients.put(client(10L, 1L, "Иванов", "123456"));
        users.put(1L, "ivanov@example.com");

        ClientProfile profile = directory.findById(10L).orElseThrow();

        assertThat(profile.userId()).isEqualTo(1L);
        assertThat(profile.email()).isEqualTo("ivanov@example.com");
        assertThat(profile.fullName()).isEqualTo("Иванов Иван");
        assertThat(profile.passportMasked()).isEqualTo("**** 123456");
    }

    @Test
    void emptyBatchDoesNotQueryUsers() {
        assertThat(directory.findAllByIds(List.of())).isEmpty();
        assertThat(users.batchCalls).isZero();
    }

    @Test
    void clientIdIsResolvedFromUserId() {
        clients.put(client(10L, 1L, "Иванов", "123456"));

        assertThat(directory.findClientIdByUserId(1L)).contains(10L);
        assertThat(directory.findClientIdByUserId(99L)).isEmpty();
    }

    @Test
    void documentsAreCurrentOnlyWhenVerifiedAfterTheLastChange() {
        clients.put(client(
                10L,
                1L,
                "Иванов",
                "123456",
                OffsetDateTime.parse("2026-11-01T10:00:00Z"),
                OffsetDateTime.parse("2026-11-10T10:00:00Z")));
        clients.put(client(
                11L,
                2L,
                "Петров",
                "654321",
                OffsetDateTime.parse("2026-11-10T10:00:00Z"),
                OffsetDateTime.parse("2026-11-01T10:00:00Z")));

        Map<Long, ClientProfile> profiles = directory.findAllByIds(List.of(10L, 11L));

        assertThat(profiles.get(10L).documentsCurrent()).isFalse();
        assertThat(profiles.get(10L).documentsChangedAt()).isEqualTo(OffsetDateTime.parse("2026-11-10T10:00:00Z"));
        assertThat(profiles.get(11L).documentsCurrent()).isTrue();
    }

    @Test
    void verifiedProfileWithoutExplicitLockStillReportsLockMoment() {
        OffsetDateTime verifiedAt = OffsetDateTime.parse("2026-11-10T10:00:00Z");
        clients.put(client(10L, 1L, "Иванов", "123456"));
        clients.put(client(11L, 2L, "Петров", "654321", verifiedAt, null));

        Map<Long, ClientProfile> profiles = directory.findAllByIds(List.of(10L, 11L));

        assertThat(profiles.get(10L).profileLockedAt()).isNull();
        assertThat(profiles.get(11L).profileLockedAt()).isEqualTo(verifiedAt);
    }

    private static Client client(long id, long userId, String lastName, String passportNumber) {
        return client(id, userId, lastName, passportNumber, null, null);
    }

    private static Client client(
            long id,
            long userId,
            String lastName,
            String passportNumber,
            OffsetDateTime verifiedAt,
            OffsetDateTime changedAt) {
        return new Client(
                id,
                userId,
                lastName,
                "Иван",
                null,
                LocalDate.of(1990, 1, 1),
                "+79990000000",
                "1234",
                passportNumber,
                verifiedAt,
                changedAt,
                null);
    }

    private static final class InMemoryClients implements ClientRepository {

        private final Map<Long, Client> storage = new HashMap<>();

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
            List<Client> found = new ArrayList<>();
            for (Long id : clientIds) {
                Client client = storage.get(id);
                if (client != null) {
                    found.add(client);
                }
            }
            return found;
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
            storage.put(client.id(), client);
            return client;
        }
    }

    private static final class RecordingUsers implements UserDirectory {

        private final Map<Long, UserSummary> storage = new HashMap<>();
        private int batchCalls;
        private int singleCalls;

        private void put(long id, String email) {
            storage.put(id, new UserSummary(id, email));
        }

        @Override
        public Optional<UserSummary> findById(Long id) {
            singleCalls++;
            return Optional.ofNullable(storage.get(id));
        }

        @Override
        public Optional<UserSummary> findByEmail(String email) {
            return storage.values().stream()
                    .filter(user -> user.email().equals(email))
                    .findFirst();
        }

        @Override
        public Map<Long, UserSummary> findAllByIds(Collection<Long> ids) {
            batchCalls++;
            Map<Long, UserSummary> found = new HashMap<>();
            for (Long id : ids) {
                UserSummary user = storage.get(id);
                if (user != null) {
                    found.put(id, user);
                }
            }
            return found;
        }
    }
}
