package ru.vivt.creditpipeline.applications.adapter.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BorrowerProfileJpaRepository extends JpaRepository<BorrowerProfileEntity, Long> {

    Optional<BorrowerProfileEntity> findByApplicationId(Long applicationId);
}
