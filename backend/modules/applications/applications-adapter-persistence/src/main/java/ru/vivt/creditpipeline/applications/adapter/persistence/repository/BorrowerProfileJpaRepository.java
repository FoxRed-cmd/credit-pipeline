package ru.vivt.creditpipeline.applications.adapter.persistence.repository;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.BorrowerProfileEntity;

public interface BorrowerProfileJpaRepository extends JpaRepository<BorrowerProfileEntity, Long> {

    Optional<BorrowerProfileEntity> findByApplicationId(Long applicationId);

    @Query("select p.application.id from BorrowerProfileEntity p where p.application.id in :applicationIds")
    Set<Long> findApplicationIdsWithProfile(@Param("applicationIds") Collection<Long> applicationIds);
}
