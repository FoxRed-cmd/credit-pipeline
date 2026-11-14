package ru.vivt.creditpipeline.notifications.usecase.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryRows;

/** Хранилище outbox доставок; реализуется persistence-адаптером. */
public interface NotificationDeliveryRepository {

    /** Сохраняет задание и возвращает его с присвоенным идентификатором. */
    NotificationDelivery save(NotificationDelivery delivery);

    Optional<NotificationDelivery> findById(long id);

    /** Доставки для админки, новые сверху; {@code status == null} — без фильтра. */
    DeliveryRows findPage(DeliveryStatus status, int page, int size);

    /**
     * Забирает готовые задания, блокируя строки до конца транзакции
     * ({@code FOR UPDATE SKIP LOCKED}): несколько экземпляров не отправят письмо дважды.
     */
    List<NotificationDelivery> lockDueBatch(OffsetDateTime now, int batchSize);

    void markSending(long deliveryId);

    void markSent(long deliveryId, OffsetDateTime sentAt);

    void markFailed(long deliveryId, int attempts, OffsetDateTime nextAttemptAt, String lastError);

    void markDead(long deliveryId, int attempts, String lastError);

    /** Ручной повтор из админки: счётчик, ошибка и время следующей попытки сбрасываются. */
    NotificationDelivery resetToPending(long deliveryId, OffsetDateTime now);
}
