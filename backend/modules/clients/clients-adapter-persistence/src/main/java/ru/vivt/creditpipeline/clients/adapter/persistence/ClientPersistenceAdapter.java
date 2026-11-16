package ru.vivt.creditpipeline.clients.adapter.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.clients.adapter.persistence.entity.ClientEntity;
import ru.vivt.creditpipeline.clients.adapter.persistence.mapper.ClientPersistenceMapper;
import ru.vivt.creditpipeline.clients.adapter.persistence.repository.ClientJpaRepository;
import ru.vivt.creditpipeline.clients.domain.model.Client;
import ru.vivt.creditpipeline.clients.usecase.port.out.ClientRepository;

/** JPA-реализация порта профилей: схема {@code clients}, сущность не выходит наружу. */
@Component
class ClientPersistenceAdapter implements ClientRepository {

    private final ClientJpaRepository repository;
    private final ClientPersistenceMapper mapper;

    ClientPersistenceAdapter(ClientJpaRepository repository, ClientPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<Client> findByUserId(Long userId) {
        return repository.findByUserId(userId).map(mapper::toDomain);
    }

    @Override
    public Optional<Client> findById(Long clientId) {
        return repository.findById(clientId).map(mapper::toDomain);
    }

    @Override
    public Optional<Client> findByPassport(String series, String number) {
        return repository.findByPassportSeriesAndPassportNumber(series, number).map(mapper::toDomain);
    }

    @Override
    public List<Client> findAllByIds(Collection<Long> clientIds) {
        return repository.findAllByIdIn(clientIds).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<Client> findByLastNameContaining(String fragment) {
        return repository.findByLastNameContainingIgnoreCase(fragment).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public Client save(Client client) {
        ClientEntity entity = client.id() == null
                ? new ClientEntity(client.userId())
                : repository.findById(client.id()).orElseThrow();
        entity.setLastName(client.lastName());
        entity.setFirstName(client.firstName());
        entity.setMiddleName(client.middleName());
        entity.setBirthDate(client.birthDate());
        entity.setPhone(client.phone());
        entity.setPassportSeries(client.passportSeries());
        entity.setPassportNumber(client.passportNumber());
        entity.setDocumentsVerifiedAt(client.documentsVerifiedAt());
        entity.setDocumentsChangedAt(client.documentsChangedAt());
        entity.setProfileLockedAt(client.profileLockedAt());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }
}
