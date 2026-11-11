package ru.vivt.creditpipeline.core.adapter.out.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.CreditApplicationEntity;

public interface CreditApplicationJpaRepository
        extends JpaRepository<CreditApplicationEntity, Long>, JpaSpecificationExecutor<CreditApplicationEntity> {}
