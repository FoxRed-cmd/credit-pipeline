package ru.vivt.creditpipeline.decision.adapter.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.CreditDecisionEntity;

public interface CreditDecisionJpaRepository extends JpaRepository<CreditDecisionEntity, Long> {}
