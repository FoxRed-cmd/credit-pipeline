package ru.vivt.creditpipeline.notifications.adapter.persistence.repository;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationDeliveryEntity;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;

public interface NotificationDeliveryJpaRepository extends JpaRepository<NotificationDeliveryEntity, Long> {

    /** Фильтр админского экрана: только выбранный статус. */
    Page<NotificationDeliveryEntity> findAllByStatus(DeliveryStatus status, Pageable pageable);

    /**
     * Забирает просроченные задания, блокируя строки до конца транзакции: второй экземпляр
     * пропустит их и не отправит письмо дважды. {@code FAILED} с наступившей паузой — это
     * тоже готовое задание; {@code SENDING} в выборку не попадает, потому что живёт только
     * внутри транзакции отправки.
     */
    @Query(nativeQuery = true, value = """
            SELECT d.*
              FROM notifications.notification_deliveries d
             WHERE d.status IN ('PENDING', 'FAILED')
               AND d.next_attempt_at <= :now
             ORDER BY d.next_attempt_at, d.id
             LIMIT :batchSize
               FOR UPDATE SKIP LOCKED
            """)
    List<NotificationDeliveryEntity> lockDueBatch(@Param("now") OffsetDateTime now, @Param("batchSize") int batchSize);
}
