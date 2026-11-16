package ru.vivt.creditpipeline.notifications.adapter.persistence.repository;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.TransactionalEmailEntity;

public interface TransactionalEmailJpaRepository extends JpaRepository<TransactionalEmailEntity, Long> {

    /**
     * Забирает просроченные задания, блокируя строки до конца транзакции: второй экземпляр
     * пропустит их и не отправит письмо дважды. {@code SENDING} в выборку не попадает, потому
     * что живёт только внутри транзакции отправки.
     */
    @Query(nativeQuery = true, value = """
            SELECT e.*
              FROM notifications.transactional_emails e
             WHERE e.status IN ('PENDING', 'FAILED')
               AND e.next_attempt_at <= :now
             ORDER BY e.next_attempt_at, e.id
             LIMIT :batchSize
               FOR UPDATE SKIP LOCKED
            """)
    List<TransactionalEmailEntity> lockDueBatch(@Param("now") OffsetDateTime now, @Param("batchSize") int batchSize);
}
