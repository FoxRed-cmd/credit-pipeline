package ru.vivt.creditpipeline.applications.adapter.persistence.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.ApplicationStatusHistoryEntity;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

public interface StatusHistoryJpaRepository extends JpaRepository<ApplicationStatusHistoryEntity, Long> {

    List<ApplicationStatusHistoryEntity> findByApplicationIdOrderByChangedAtAscIdAsc(Long applicationId);

    boolean existsByApplicationClientIdAndToStatusInAndChangedAtGreaterThanEqual(
            Long clientId, Collection<ApplicationStatus> statuses, OffsetDateTime since);
}
