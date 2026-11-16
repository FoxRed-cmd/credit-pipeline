package ru.vivt.creditpipeline.clients.usecase.service;

import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.clients.api.port.ClientDocumentVerification;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;

/** Отметка «документы проверены» в профиле клиента после ручного одобрения заявки. */
@Service
@Transactional
public class ClientDocumentVerificationService implements ClientDocumentVerification {

    private final ClientRepository clients;

    public ClientDocumentVerificationService(ClientRepository clients) {
        this.clients = clients;
    }

    @Override
    public void markVerified(long clientId, OffsetDateTime verifiedAt) {
        clients.findById(clientId)
                .filter(client -> isNewer(client, verifiedAt))
                .map(client -> client.withDocumentsVerifiedAt(verifiedAt))
                .ifPresent(clients::save);
    }

    /** Более поздняя отметка не перетирается повторной проверкой в той же транзакции. */
    private static boolean isNewer(Client client, OffsetDateTime verifiedAt) {
        return client.documentsVerifiedAt() == null
                || !client.documentsVerifiedAt().isAfter(verifiedAt);
    }
}
