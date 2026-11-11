package ru.vivt.creditpipeline.core.adapter.out.persistence.adapter;

import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.ClientEntity;
import ru.vivt.creditpipeline.core.adapter.out.persistence.mapper.ClientPersistenceMapper;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.ClientJpaRepository;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.UserJpaRepository;
import ru.vivt.creditpipeline.core.application.port.out.ClientRepository;
import ru.vivt.creditpipeline.core.domain.model.Client;

@Component
public class ClientPersistenceAdapter implements ClientRepository {

    private final ClientJpaRepository repository;
    private final UserJpaRepository users;
    private final ClientPersistenceMapper mapper;

    public ClientPersistenceAdapter(
            ClientJpaRepository repository, UserJpaRepository users, ClientPersistenceMapper mapper) {
        this.repository = repository;
        this.users = users;
        this.mapper = mapper;
    }

    @Override
    public Optional<Client> findByUserId(Long userId) {
        return repository.findByUserId(userId).map(mapper::toDomain);
    }

    @Override
    public Optional<Client> findByPassport(String series, String number) {
        return repository.findByPassportSeriesAndPassportNumber(series, number).map(mapper::toDomain);
    }

    @Override
    public Client save(Client client, Long userId) {
        ClientEntity entity = client.id() == null
                ? new ClientEntity(users.getReferenceById(userId))
                : repository.findById(client.id()).orElseThrow();
        entity.setLastName(client.lastName());
        entity.setFirstName(client.firstName());
        entity.setMiddleName(client.middleName());
        entity.setBirthDate(client.birthDate());
        entity.setPhone(client.phone());
        entity.setPassportSeries(client.passportSeries());
        entity.setPassportNumber(client.passportNumber());
        entity.setDocumentsVerifiedAt(client.documentsVerifiedAt());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }
}
