package ru.vivt.creditpipeline.core.internal.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.core.internal.entity.ApplicationStatusHistoryEntity;

public interface ApplicationStatusHistoryRepository extends JpaRepository<ApplicationStatusHistoryEntity, Long> {

    List<ApplicationStatusHistoryEntity> findByApplicationIdOrderByChangedAtAscIdAsc(Long applicationId);
}
