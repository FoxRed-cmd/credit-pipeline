package ru.vivt.creditpipeline.applications.adapter.persistence.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.BorrowerProfileEntity;

public interface BorrowerProfileJpaRepository extends JpaRepository<BorrowerProfileEntity, Long> {

    Optional<BorrowerProfileEntity> findByApplicationId(Long applicationId);
}
