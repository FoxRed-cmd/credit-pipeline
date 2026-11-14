package ru.vivt.creditpipeline.notifications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.usecase.error.DeliveryNotFoundException;
import ru.vivt.creditpipeline.notifications.usecase.error.DeliveryNotRetryableException;
import ru.vivt.creditpipeline.notifications.usecase.port.in.RetryDelivery;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryView;

/** Ручной повтор из админки: счётчик и ошибка сбрасываются, задание снова готово. */
@Service
@Transactional
public class RetryDeliveryService implements RetryDelivery {

    private final NotificationDeliveryRepository deliveries;
    private final DeliveryViewAssembler assembler;
    private final Clock clock;

    public RetryDeliveryService(
            NotificationDeliveryRepository deliveries, DeliveryViewAssembler assembler, Clock clock) {
        this.deliveries = deliveries;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    public DeliveryView retry(long deliveryId) {
        NotificationDelivery delivery = deliveries.findById(deliveryId).orElseThrow(DeliveryNotFoundException::new);
        if (!delivery.isRetryable()) {
            throw new DeliveryNotRetryableException();
        }
        NotificationDelivery reset = deliveries.resetToPending(deliveryId, OffsetDateTime.now(clock));
        return assembler.assemble(reset);
    }
}
