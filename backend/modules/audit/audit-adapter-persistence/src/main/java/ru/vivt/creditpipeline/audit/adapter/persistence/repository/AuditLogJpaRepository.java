package ru.vivt.creditpipeline.audit.adapter.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.vivt.creditpipeline.audit.adapter.persistence.entity.AuditLogEntity;

public interface AuditLogJpaRepository
        extends JpaRepository<AuditLogEntity, Long>, JpaSpecificationExecutor<AuditLogEntity> {}
