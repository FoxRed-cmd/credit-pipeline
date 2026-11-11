package ru.vivt.creditpipeline.core.adapter.out.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.BorrowerProfileEntity;

public interface BorrowerProfileJpaRepository extends JpaRepository<BorrowerProfileEntity, Long> {

    Optional<BorrowerProfileEntity> findByApplicationId(Long applicationId);
}
