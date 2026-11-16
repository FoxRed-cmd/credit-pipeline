package ru.vivt.creditpipeline.clients.usecase.service;

import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.clients.api.port.ClientDocumentSet;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;

/**
 * Отметка изменения набора документов (ADR 0024). Документы сообщают о добавлении, удалении
 * и замене обязательного файла через {@link ClientDocumentSet}; замок профиля не трогается.
 */
@Service
@Transactional
public class ClientDocumentSetService implements ClientDocumentSet {

    private final ClientRepository clients;

    public ClientDocumentSetService(ClientRepository clients) {
        this.clients = clients;
    }

    @Override
    public void markChanged(long userId, OffsetDateTime changedAt) {
        if (changedAt == null) {
            return;
        }
        clients.findByUserId(userId)
                .map(client -> client.withDocumentsChangedAt(changedAt))
                .ifPresent(clients::save);
    }
}
