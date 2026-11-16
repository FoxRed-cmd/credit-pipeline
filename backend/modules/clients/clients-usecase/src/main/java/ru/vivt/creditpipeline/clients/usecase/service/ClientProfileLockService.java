package ru.vivt.creditpipeline.clients.usecase.service;

import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.clients.api.port.ClientProfileLock;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;

/** Ставит замок профиля после ручного решения специалиста (ADR 0022); идемпотентно. */
@Service
@Transactional
public class ClientProfileLockService implements ClientProfileLock {

    private final ClientRepository clients;

    public ClientProfileLockService(ClientRepository clients) {
        this.clients = clients;
    }

    @Override
    public boolean lockProfile(long clientId, OffsetDateTime lockedAt) {
        Client client = clients.findById(clientId).orElse(null);
        if (client == null || client.profileLockedAt() != null) {
            return false;
        }
        clients.save(locked(client, lockedAt));
        return true;
    }

    private static Client locked(Client client, OffsetDateTime lockedAt) {
        return new Client(
                client.id(),
                client.userId(),
                client.lastName(),
                client.firstName(),
                client.middleName(),
                client.birthDate(),
                client.phone(),
                client.passportSeries(),
                client.passportNumber(),
                client.documentsVerifiedAt(),
                lockedAt);
    }
}
