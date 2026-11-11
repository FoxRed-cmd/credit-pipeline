package ru.vivt.creditpipeline.notifications.adapter.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationJpaRepository extends JpaRepository<NotificationEntity, Long> {

    List<NotificationEntity> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
