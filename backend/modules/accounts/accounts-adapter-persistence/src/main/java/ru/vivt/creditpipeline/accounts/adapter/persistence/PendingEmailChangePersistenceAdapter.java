package ru.vivt.creditpipeline.accounts.adapter.persistence;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.adapter.persistence.entity.PendingEmailChangeEntity;
import ru.vivt.creditpipeline.accounts.adapter.persistence.mapper.PendingEmailChangePersistenceMapper;
import ru.vivt.creditpipeline.accounts.adapter.persistence.repository.PendingEmailChangeJpaRepository;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;
import ru.vivt.creditpipeline.accounts.usecase.port.out.PendingEmailChangeRepository;

/** JPA-реализация очереди ожидающих смен почты. */
@Component
class PendingEmailChangePersistenceAdapter implements PendingEmailChangeRepository {

    private final PendingEmailChangeJpaRepository repository;
    private final PendingEmailChangePersistenceMapper mapper;

    PendingEmailChangePersistenceAdapter(
            PendingEmailChangeJpaRepository repository, PendingEmailChangePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PendingEmailChange save(PendingEmailChange change) {
        PendingEmailChangeEntity saved = repository.saveAndFlush(mapper.toEntity(change));
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<PendingEmailChange> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(mapper::toDomain);
    }

    @Override
    public Optional<PendingEmailChange> findActiveByUserId(long userId) {
        return repository
                .findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(userId)
                .map(mapper::toDomain);
    }

    @Override
    public void markActiveUsedByUserId(long userId, OffsetDateTime usedAt) {
        repository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(userId).ifPresent(change -> {
            change.markUsed(usedAt);
            // Отметка обязана попасть в базу до INSERT новой строки: Hibernate на общем flush
            // выполняет вставки раньше обновлений, и частичный UNIQUE (user_id) WHERE used_at
            // IS NULL не пропустил бы новый запрос.
            repository.saveAndFlush(change);
        });
    }

    @Override
    public void deleteActiveByUserId(long userId) {
        repository.deleteByUserIdAndUsedAtIsNull(userId);
    }

    @Override
    public OffsetDateTime findLatestUsedAt(long userId) {
        return repository.findLatestUsedAt(userId);
    }

    @Override
    public void markUsed(long id, OffsetDateTime usedAt) {
        repository.findById(id).ifPresent(change -> change.markUsed(usedAt));
    }
}
