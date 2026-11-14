package ru.vivt.creditpipeline.decision.adapter.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.CreditContractEntity;

public interface CreditContractJpaRepository extends JpaRepository<CreditContractEntity, Long> {

    Optional<CreditContractEntity> findByApplicationId(Long applicationId);
}
