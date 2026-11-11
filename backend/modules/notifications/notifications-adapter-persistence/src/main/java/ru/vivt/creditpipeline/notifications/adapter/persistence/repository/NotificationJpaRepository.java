package ru.vivt.creditpipeline.notifications.adapter.persistence.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationEntity;

public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, Long> {

    List<NotificationEntity> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
