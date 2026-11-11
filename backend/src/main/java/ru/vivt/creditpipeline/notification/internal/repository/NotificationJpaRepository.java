package ru.vivt.creditpipeline.notification.internal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.notification.internal.entity.NotificationEntity;

public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, Long> {}
