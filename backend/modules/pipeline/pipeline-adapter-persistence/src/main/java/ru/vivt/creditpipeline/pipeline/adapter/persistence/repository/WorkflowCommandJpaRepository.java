package ru.vivt.creditpipeline.pipeline.adapter.persistence.repository;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.pipeline.adapter.persistence.entity.WorkflowCommandEntity;

public interface WorkflowCommandJpaRepository extends JpaRepository<WorkflowCommandEntity, Long> {

    /**
     * Забирает пачку готовых команд, блокируя строки до конца транзакции. Пока предыдущая
     * команда заявки не доставлена ({@code PENDING} или {@code DEAD}), более поздние не
     * выбираются: порядок команд одной заявки сохраняется, а {@code DEAD} ждёт ручного
     * повтора из админки (тикет 13).
     */
    @Query(nativeQuery = true, value = """
            SELECT c.*
              FROM pipeline.workflow_commands c
             WHERE c.status = 'PENDING'
               AND c.next_attempt_at <= :now
               AND NOT EXISTS (
                     SELECT 1
                       FROM pipeline.workflow_commands earlier
                      WHERE earlier.application_id = c.application_id
                        AND earlier.id < c.id
                        AND earlier.status <> 'SENT')
             ORDER BY c.application_id, c.id
             LIMIT :batchSize
               FOR UPDATE SKIP LOCKED
            """)
    List<WorkflowCommandEntity> lockDueBatch(@Param("now") OffsetDateTime now, @Param("batchSize") int batchSize);
}
