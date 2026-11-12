package ru.vivt.creditpipeline.scoring.adapter.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.scoring.adapter.persistence.entity.ScoringRunEntity;

public interface ScoringRunJpaRepository extends JpaRepository<ScoringRunEntity, Long> {

    Optional<ScoringRunEntity> findFirstByApplicationIdOrderByCreatedAtDescIdDesc(Long applicationId);
}
