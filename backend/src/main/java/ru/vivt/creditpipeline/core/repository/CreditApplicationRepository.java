package ru.vivt.creditpipeline.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.vivt.creditpipeline.core.entity.CreditApplicationEntity;

public interface CreditApplicationRepository
        extends JpaRepository<CreditApplicationEntity, Long>, JpaSpecificationExecutor<CreditApplicationEntity> {}
