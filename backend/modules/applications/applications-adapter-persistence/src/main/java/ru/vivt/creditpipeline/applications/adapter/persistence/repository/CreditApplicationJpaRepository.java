package ru.vivt.creditpipeline.applications.adapter.persistence.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

public interface CreditApplicationJpaRepository
        extends JpaRepository<CreditApplicationEntity, Long>, JpaSpecificationExecutor<CreditApplicationEntity> {

    boolean existsByClientIdAndStatusInAndUpdatedAtGreaterThanEqual(
            Long clientId, Collection<ApplicationStatus> statuses, OffsetDateTime since);
}
