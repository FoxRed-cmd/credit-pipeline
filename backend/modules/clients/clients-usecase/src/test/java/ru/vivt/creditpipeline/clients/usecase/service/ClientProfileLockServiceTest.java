package ru.vivt.creditpipeline.clients.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;

/** Замок профиля ставится один раз и не перетирается повторным решением специалиста. */
class ClientProfileLockServiceTest {

    private static final long CLIENT_ID = 42L;

    private final InMemoryClients clients = new InMemoryClients();
    private final ClientProfileLockService service = new ClientProfileLockService(clients);

    @Test
    void firstLockSetsTimestampAndSecondKeepsIt() {
        clients.put(client(null));
        OffsetDateTime first = OffsetDateTime.parse("2026-01-15T10:00:00Z");
        OffsetDateTime later = OffsetDateTime.parse("2026-03-01T10:00:00Z");

        assertThat(service.lockProfile(CLIENT_ID, first)).isTrue();
        assertThat(service.lockProfile(CLIENT_ID, later)).isFalse();

        Client locked = clients.findById(CLIENT_ID).orElseThrow();
        assertThat(locked.profileLockedAt()).isEqualTo(first);
        assertThat(locked.documentsVerifiedAt()).isNull();
    }

    @Test
    void missingClientIsIgnored() {
        assertThat(service.lockProfile(CLIENT_ID, OffsetDateTime.parse("2026-01-15T10:00:00Z")))
                .isFalse();
        assertThat(clients.saves).isEmpty();
    }

    private static Client client(OffsetDateTime lockedAt) {
        return new Client(
                CLIENT_ID,
                7L,
                "Блинов",
                "Кирилл",
                null,
                LocalDate.of(1998, 4, 12),
                "+79001234567",
                "1234",
                "123456",
                null,
                null,
                lockedAt);
    }

    private static final class InMemoryClients implements ClientRepository {

        private final Map<Long, Client> storage = new HashMap<>();
        private final List<Client> saves = new java.util.ArrayList<>();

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
