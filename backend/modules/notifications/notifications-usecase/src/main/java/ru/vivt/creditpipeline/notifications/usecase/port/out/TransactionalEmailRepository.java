package ru.vivt.creditpipeline.notifications.usecase.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmail;

/** Хранилище outbox транзакционных писем; реализуется persistence-адаптером. */
public interface TransactionalEmailRepository {

    TransactionalEmail save(TransactionalEmail email);

    /**
     * Забирает готовые задания, блокируя строки до конца транзакции
     * ({@code FOR UPDATE SKIP LOCKED}): несколько экземпляров не отправят письмо дважды.
     */
    List<TransactionalEmail> lockDueBatch(OffsetDateTime now, int batchSize);

    void markSending(long emailId);

    /** Отмечает письмо отправленным и стирает переменные шаблона: токен в базе больше не нужен. */
    void markSent(long emailId, OffsetDateTime sentAt);

    void markFailed(long emailId, int attempts, OffsetDateTime nextAttemptAt, String lastError);

    void markDead(long emailId, int attempts, String lastError);
}
