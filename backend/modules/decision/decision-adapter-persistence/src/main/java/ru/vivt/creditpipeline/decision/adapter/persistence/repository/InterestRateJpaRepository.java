package ru.vivt.creditpipeline.decision.adapter.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.InterestRateEntity;

public interface InterestRateJpaRepository extends JpaRepository<InterestRateEntity, Long> {

    Optional<InterestRateEntity> findFirstByScoreMinLessThanEqualAndScoreMaxGreaterThanEqualOrderByScoreMinDesc(
            Integer scoreMin, Integer scoreMax);
}
