package ru.vivt.creditpipeline.clients.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.domain.model.PassportMasker;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;

/**
 * Справочник клиентов: обогащает профиль email из {@code accounts-api} и вычисляет
 * маску паспорта. Пакетное чтение делает один запрос к клиентам и один к пользователям.
 * Актуальность документов считается здесь же, чтобы все читатели видели одно состояние.
 */
@Service
@Transactional(readOnly = true)
public class ClientDirectoryService implements ClientDirectory {

    private final ClientRepository clients;
    private final UserDirectory users;
    private final Clock clock;

    public ClientDirectoryService(ClientRepository clients, UserDirectory users, Clock clock) {
        this.clients = clients;
        this.users = users;
        this.clock = clock;
    }

    @Override
    public Optional<ClientProfile> findByUserId(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return clients.findByUserId(userId).map(this::toProfile);
    }

    @Override
    public Optional<ClientProfile> findById(Long clientId) {
        if (clientId == null) {
            return Optional.empty();
        }
        return clients.findById(clientId).map(this::toProfile);
    }

    @Override
    public Map<Long, ClientProfile> findAllByIds(Collection<Long> clientIds) {
        if (clientIds == null || clientIds.isEmpty()) {
            return Map.of();
        }
        List<Client> found = clients.findAllByIds(clientIds);
        List<Long> userIds = found.stream().map(Client::userId).distinct().toList();
        Map<Long, UserSummary> usersById = users.findAllByIds(userIds);
        OffsetDateTime now = OffsetDateTime.now(clock);
        return found.stream()
                .collect(
                        Collectors.toMap(Client::id, client -> toProfile(client, usersById.get(client.userId()), now)));
    }

    @Override
    public List<Long> findIdsByLastNameContaining(String fragment) {
        if (fragment == null || fragment.isBlank()) {
            return List.of();
        }
        return clients.findByLastNameContaining(fragment.trim()).stream()
                .map(Client::id)
                .toList();
    }

    @Override
    public Optional<Long> findClientIdByUserId(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return clients.findByUserId(userId).map(Client::id);
    }

    private ClientProfile toProfile(Client client) {
        return toProfile(client, users.findById(client.userId()).orElse(null), OffsetDateTime.now(clock));
    }

    private static ClientProfile toProfile(Client client, UserSummary user, OffsetDateTime now) {
        return new ClientProfile(
                client.id(),
                client.userId(),
                user == null ? null : user.email(),
                client.lastName(),
                client.firstName(),
                client.middleName(),
                client.birthDate(),
                client.phone(),
                client.passportSeries(),
                client.passportNumber(),
                PassportMasker.mask(client.passportNumber()),
                client.documentsVerifiedAt(),
                client.documentsChangedAt(),
                client.documentsCurrent(now),
                client.profileLockedSince());
    }
}
