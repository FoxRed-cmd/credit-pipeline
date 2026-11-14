package ru.vivt.creditpipeline.notifications.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.usecase.port.in.ListDeliveries;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryPage;

/** Читает доставки для админки, новые сверху. */
@Service
@Transactional(readOnly = true)
public class ListDeliveriesService implements ListDeliveries {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationDeliveryRepository deliveries;

    public ListDeliveriesService(NotificationDeliveryRepository deliveries) {
        this.deliveries = deliveries;
    }

    @Override
    public DeliveryPage list(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return deliveries.findPage(safePage, safeSize);
    }
}
