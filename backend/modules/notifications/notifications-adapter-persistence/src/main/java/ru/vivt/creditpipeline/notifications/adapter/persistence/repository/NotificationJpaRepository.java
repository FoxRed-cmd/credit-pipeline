package ru.vivt.creditpipeline.notifications.adapter.persistence.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationEntity;

public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, Long> {

    /** Непрочитанные сверху, внутри группы — новые первыми (спека 04 §3.8). */
    @Query("""
            select notification from NotificationEntity notification
            where notification.userId = :userId
            order by case when notification.readAt is null then 0 else 1 end,
                     notification.createdAt desc, notification.id desc
            """)
    Page<NotificationEntity> findPageByUserId(@Param("userId") Long userId, Pageable pageable);
}
