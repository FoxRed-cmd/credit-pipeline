package ru.vivt.creditpipeline.core.adapter.out.persistence.adapter;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.core.adapter.out.persistence.mapper.UserPersistenceMapper;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.UserJpaRepository;
import ru.vivt.creditpipeline.core.application.port.out.UserRepository;
import ru.vivt.creditpipeline.core.domain.model.User;

@Component
public class UserPersistenceAdapter implements UserRepository {

    private final UserJpaRepository repository;
    private final UserPersistenceMapper mapper;

    public UserPersistenceAdapter(UserJpaRepository repository, UserPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<User> findByKeycloakId(UUID keycloakId) {
        return repository.findByKeycloakId(keycloakId).map(mapper::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email).map(mapper::toDomain);
    }

    @Override
    public Optional<User> findById(Long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public User insertIfAbsent(UUID keycloakId, String email, OffsetDateTime createdAt) {
        repository.insertIfAbsent(keycloakId, email, createdAt);
        return repository
                .findByKeycloakId(keycloakId)
                .map(mapper::toDomain)
                .orElseThrow(() -> new IllegalStateException("Не удалось создать пользователя"));
    }

    @Override
    public void updateEmail(Long id, String email) {
        repository.findById(id).ifPresent(entity -> entity.setEmail(email));
    }
}
