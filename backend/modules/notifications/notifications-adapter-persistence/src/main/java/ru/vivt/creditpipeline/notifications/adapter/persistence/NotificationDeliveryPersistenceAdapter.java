package ru.vivt.creditpipeline.notifications.adapter.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationDeliveryEntity;
import ru.vivt.creditpipeline.notifications.adapter.persistence.mapper.NotificationDeliveryPersistenceMapper;
import ru.vivt.creditpipeline.notifications.adapter.persistence.repository.NotificationDeliveryJpaRepository;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryRows;

/**
 * JPA-реализация outbox доставок. Методы отметок вызываются внутри транзакции шедуллера:
 * {@code FOR UPDATE SKIP LOCKED} держит строки до коммита, поэтому отметка и отправка
 * фиксируются вместе.
 */
@Component
class NotificationDeliveryPersistenceAdapter implements NotificationDeliveryRepository {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final NotificationDeliveryJpaRepository deliveries;
    private final NotificationDeliveryPersistenceMapper mapper;

    NotificationDeliveryPersistenceAdapter(
            NotificationDeliveryJpaRepository deliveries, NotificationDeliveryPersistenceMapper mapper) {
        this.deliveries = deliveries;
        this.mapper = mapper;
    }

    @Override
    public NotificationDelivery save(NotificationDelivery delivery) {
        NotificationDeliveryEntity saved = deliveries.saveAndFlush(mapper.toEntity(delivery));
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<NotificationDelivery> findById(long id) {
        return deliveries.findById(id).map(mapper::toDomain);
    }

    @Override
    public DeliveryRows findPage(DeliveryStatus status, int page, int size) {
        PageRequest request = PageRequest.of(page, size, NEWEST_FIRST);
        Page<NotificationDeliveryEntity> found =
                status == null ? deliveries.findAll(request) : deliveries.findAllByStatus(status, request);
        return new DeliveryRows(
                found.getContent().stream().map(mapper::toDomain).toList(),
                found.getNumber(),
                found.getSize(),
                found.getTotalElements(),
                found.getTotalPages());
    }

    @Override
    public List<NotificationDelivery> lockDueBatch(OffsetDateTime now, int batchSize) {
        return deliveries.lockDueBatch(now, batchSize).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public void markSending(long deliveryId) {
        delivery(deliveryId).markSending();
    }

    @Override
    public void markSent(long deliveryId, OffsetDateTime sentAt) {
        delivery(deliveryId).markSent(sentAt);
    }

    @Override
    public void markFailed(long deliveryId, int attempts, OffsetDateTime nextAttemptAt, String lastError) {
        delivery(deliveryId).markFailed(attempts, nextAttemptAt, lastError);
    }

    @Override
    public void markDead(long deliveryId, int attempts, String lastError) {
        delivery(deliveryId).markDead(attempts, lastError);
    }

    @Override
    public NotificationDelivery resetToPending(long deliveryId, OffsetDateTime now) {
        NotificationDeliveryEntity delivery = delivery(deliveryId);
        delivery.resetToPending(now);
        deliveries.flush();
        return mapper.toDomain(delivery);
    }

    private NotificationDeliveryEntity delivery(long deliveryId) {
        return deliveries
                .findById(deliveryId)
                .orElseThrow(() -> new IllegalStateException("Доставка %d исчезла".formatted(deliveryId)));
    }
}
