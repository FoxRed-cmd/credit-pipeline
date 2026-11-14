package ru.vivt.creditpipeline.audit.adapter.persistence;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.audit.adapter.persistence.entity.AuditLogEntity;
import ru.vivt.creditpipeline.audit.adapter.persistence.repository.AuditLogJpaRepository;
import ru.vivt.creditpipeline.audit.domain.model.AuditLogFilter;
import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;
import ru.vivt.creditpipeline.audit.usecase.port.out.AuditLogRepository;
import ru.vivt.creditpipeline.audit.usecase.result.AuditRecordPage;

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

    @Override
    public AuditRecordPage findPage(AuditLogFilter filter, int page, int size) {
        Page<AuditLogEntity> stored = repository.findAll(
                specification(filter),
                PageRequest.of(
                        page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        List<AuditRecord> content = stored.getContent().stream()
                .map(AuditLogPersistenceAdapter::toDomain)
                .toList();
        return new AuditRecordPage(content, stored.getTotalElements());
    }

    /** Пустые фильтры не попадают в SQL: Postgres не умеет выводить тип из {@code null}-параметра. */
    private static Specification<AuditLogEntity> specification(AuditLogFilter filter) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.from() != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.get("createdAt"), filter.from()));
            }
            if (filter.to() != null) {
                predicates.add(builder.lessThan(root.get("createdAt"), filter.to()));
            }
            if (filter.actorId() != null) {
                predicates.add(builder.equal(root.get("actorId"), filter.actorId()));
            }
            if (filter.action() != null) {
                predicates.add(builder.equal(root.get("action"), filter.action()));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static AuditRecord toDomain(AuditLogEntity entity) {
        return new AuditRecord(
                entity.getId(),
                entity.getActorId(),
                entity.getAction(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getDetails(),
                entity.getCreatedAt());
    }
}
