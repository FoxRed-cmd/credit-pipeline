package ru.vivt.creditpipeline.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.core.entity.CreditApplicationEntity;

public interface CreditApplicationRepository extends JpaRepository<CreditApplicationEntity, Long> {}
