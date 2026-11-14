package ru.vivt.creditpipeline.decision.adapter.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.CreditDecisionEntity;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;

public interface CreditDecisionJpaRepository extends JpaRepository<CreditDecisionEntity, Long> {

    Optional<CreditDecisionEntity> findFirstByApplicationIdAndDecisionOrderByIdDesc(
            Long applicationId, DecisionType decision);

    Optional<CreditDecisionEntity> findFirstByApplicationIdOrderByCreatedAtDescIdDesc(Long applicationId);
}
