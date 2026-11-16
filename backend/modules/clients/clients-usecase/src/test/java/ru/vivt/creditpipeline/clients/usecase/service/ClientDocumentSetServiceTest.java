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

/** Изменение набора документов сдвигает отметку у клиента и не трогает замок профиля. */
class ClientDocumentSetServiceTest {

    private static final long CLIENT_ID = 42L;
    private static final long USER_ID = 7L;
    private static final OffsetDateTime LOCKED_AT = OffsetDateTime.parse("2026-10-01T10:00:00Z");

    private final InMemoryClients clients = new InMemoryClients();
    private final ClientDocumentSetService service = new ClientDocumentSetService(clients);

    @Test
    void changeMovesTheTimestampAndKeepsVerificationAndLock() {
        clients.put(client(null));
        OffsetDateTime verifiedAt = OffsetDateTime.parse("2026-11-01T10:00:00Z");
        OffsetDateTime changedAt = OffsetDateTime.parse("2026-11-15T10:00:00Z");

        service.markChanged(USER_ID, changedAt);

        Client changed = clients.findById(CLIENT_ID).orElseThrow();
        assertThat(changed.documentsChangedAt()).isEqualTo(changedAt);
        assertThat(changed.documentsVerifiedAt()).isEqualTo(verifiedAt);
        assertThat(changed.profileLockedAt()).isEqualTo(LOCKED_AT);
    }

    @Test
    void missingProfileIsIgnored() {
        service.markChanged(USER_ID, OffsetDateTime.parse("2026-11-15T10:00:00Z"));

        assertThat(clients.saves).isEmpty();
    }

    private static Client client(OffsetDateTime changedAt) {
        return new Client(
                CLIENT_ID,
                USER_ID,
                "Блинов",
                "Кирилл",
                null,
                LocalDate.of(1998, 4, 12),
                "+79001234567",
                "1234",
                "123456",
                OffsetDateTime.parse("2026-11-01T10:00:00Z"),
                changedAt,
                LOCKED_AT);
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
