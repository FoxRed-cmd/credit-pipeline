package ru.vivt.creditpipeline.audit.adapter.persistence;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.audit.adapter.persistence.entity.AuditLogEntity;
import ru.vivt.creditpipeline.audit.adapter.persistence.repository.AuditLogJpaRepository;
import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;
import ru.vivt.creditpipeline.audit.usecase.port.out.AuditLogRepository;

/** JPA-адаптер журнала аудита; детали действия хранятся в JSONB. */
@Component
class AuditLogPersistenceAdapter implements AuditLogRepository {

    private final AuditLogJpaRepository repository;

    AuditLogPersistenceAdapter(AuditLogJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(AuditRecord record) {
        repository.saveAndFlush(new AuditLogEntity(
                record.actorId(),
                record.action(),
                record.entityType(),
                record.entityId(),
                record.details(),
                record.createdAt()));
    }
}
