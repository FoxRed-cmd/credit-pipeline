package ru.vivt.creditpipeline.core.adapter.out.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.ApplicationStatusHistoryEntity;

public interface StatusHistoryJpaRepository extends JpaRepository<ApplicationStatusHistoryEntity, Long> {

    List<ApplicationStatusHistoryEntity> findByApplicationIdOrderByChangedAtAscIdAsc(Long applicationId);
}
