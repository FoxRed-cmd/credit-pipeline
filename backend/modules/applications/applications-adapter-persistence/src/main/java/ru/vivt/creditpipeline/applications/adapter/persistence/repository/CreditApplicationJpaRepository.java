package ru.vivt.creditpipeline.applications.adapter.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.CreditApplicationEntity;

public interface CreditApplicationJpaRepository
        extends JpaRepository<CreditApplicationEntity, Long>, JpaSpecificationExecutor<CreditApplicationEntity> {}
