package ru.vivt.creditpipeline.applications.adapter.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StatusHistoryJpaRepository extends JpaRepository<ApplicationStatusHistoryEntity, Long> {

    List<ApplicationStatusHistoryEntity> findByApplicationIdOrderByChangedAtAscIdAsc(Long applicationId);
}
