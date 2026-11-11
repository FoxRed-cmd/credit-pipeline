package ru.vivt.creditpipeline.core.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.core.entity.BorrowerProfileEntity;

public interface BorrowerProfileRepository extends JpaRepository<BorrowerProfileEntity, Long> {

    Optional<BorrowerProfileEntity> findByApplicationId(Long applicationId);
}
