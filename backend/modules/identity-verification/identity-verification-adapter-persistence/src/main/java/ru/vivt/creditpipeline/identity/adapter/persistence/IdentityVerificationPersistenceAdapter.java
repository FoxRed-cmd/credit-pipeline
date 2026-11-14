package ru.vivt.creditpipeline.identity.adapter.persistence;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.identity.adapter.persistence.entity.IdentityVerificationEntity;
import ru.vivt.creditpipeline.identity.adapter.persistence.mapper.IdentityVerificationPersistenceMapper;
import ru.vivt.creditpipeline.identity.adapter.persistence.repository.IdentityVerificationJpaRepository;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerification;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerificationStatus;
import ru.vivt.creditpipeline.identity.usecase.port.out.IdentityVerificationRepository;

@Component
class IdentityVerificationPersistenceAdapter implements IdentityVerificationRepository {

    private final IdentityVerificationJpaRepository repository;
    private final IdentityVerificationPersistenceMapper mapper;

    IdentityVerificationPersistenceAdapter(
            IdentityVerificationJpaRepository repository, IdentityVerificationPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public IdentityVerification save(IdentityVerification verification) {
        IdentityVerificationEntity entity;
        if (verification.id() == null) {
            entity = new IdentityVerificationEntity(verification);
        } else {
            entity = repository.findById(verification.id()).orElseThrow();
            entity.apply(verification);
        }
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public Optional<IdentityVerification> findLatestForUpdate(long applicationId) {
        return repository
                .findFirstByApplicationIdOrderBySentAtDescIdDesc(applicationId)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<IdentityVerification> findLastConfirmed(long applicationId) {
        return repository
                .findFirstByApplicationIdAndStatusOrderByConfirmedAtDescIdDesc(
                        applicationId, IdentityVerificationStatus.CONFIRMED)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<OffsetDateTime> findLatestSentAt(long clientId) {
        return repository
                .findFirstByClientIdOrderBySentAtDescIdDesc(clientId)
                .map(IdentityVerificationEntity::getSentAt);
    }

    @Override
    public int countSentSince(long clientId, OffsetDateTime since) {
        return repository.countByClientIdAndSentAtGreaterThanEqual(clientId, since);
    }

    @Override
    public int expirePending(long applicationId) {
        return repository.expirePending(
                applicationId, IdentityVerificationStatus.PENDING, IdentityVerificationStatus.EXPIRED);
    }
}
