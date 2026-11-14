package ru.vivt.creditpipeline.decision.adapter.persistence.repository;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.CreditDecisionEntity;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;

public interface CreditDecisionJpaRepository extends JpaRepository<CreditDecisionEntity, Long> {

    Optional<CreditDecisionEntity> findFirstByApplicationIdAndDecisionOrderByIdDesc(
            Long applicationId, DecisionType decision);

    Optional<CreditDecisionEntity> findFirstByApplicationIdOrderByCreatedAtDescIdDesc(Long applicationId);

    @Query("select coalesce(sum(d.approvedAmount), 0) from CreditDecisionEntity d where d.decision = :decision")
    BigDecimal sumApprovedAmount(@Param("decision") DecisionType decision);
}
