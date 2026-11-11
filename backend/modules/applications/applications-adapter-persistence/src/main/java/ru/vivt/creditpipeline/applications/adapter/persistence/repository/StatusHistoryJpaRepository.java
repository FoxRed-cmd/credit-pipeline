package ru.vivt.creditpipeline.applications.adapter.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.ApplicationStatusHistoryEntity;

public interface StatusHistoryJpaRepository extends JpaRepository<ApplicationStatusHistoryEntity, Long> {

    List<ApplicationStatusHistoryEntity> findByApplicationIdOrderByChangedAtAscIdAsc(Long applicationId);
}
