package ru.vivt.creditpipeline.core.internal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.vivt.creditpipeline.core.internal.entity.CreditApplicationEntity;

public interface CreditApplicationRepository
        extends JpaRepository<CreditApplicationEntity, Long>, JpaSpecificationExecutor<CreditApplicationEntity> {}
