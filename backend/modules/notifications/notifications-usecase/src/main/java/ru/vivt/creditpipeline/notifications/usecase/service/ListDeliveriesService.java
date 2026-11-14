package ru.vivt.creditpipeline.notifications.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.usecase.port.in.ListDeliveries;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryPage;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryRows;

/** Читает доставки для админки, новые сверху, и обогащает их получателем и типом письма. */
@Service
@Transactional(readOnly = true)
public class ListDeliveriesService implements ListDeliveries {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationDeliveryRepository deliveries;
    private final DeliveryViewAssembler assembler;

    public ListDeliveriesService(NotificationDeliveryRepository deliveries, DeliveryViewAssembler assembler) {
        this.deliveries = deliveries;
        this.assembler = assembler;
    }

    @Override
    public DeliveryPage list(DeliveryStatus status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        DeliveryRows stored = deliveries.findPage(status, safePage, safeSize);
        return new DeliveryPage(
                assembler.assemble(stored.content()),
                stored.page(),
                stored.size(),
                stored.totalElements(),
                stored.totalPages());
    }
}
