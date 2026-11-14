package ru.vivt.creditpipeline.notifications.usecase.port.in;

import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryPage;

/** Входной порт админки: страница доставок с состоянием и последней ошибкой. */
public interface ListDeliveries {

    /**
     * Доставки, новые сверху; страница нумеруется с нуля. {@code status == null} — все
     * статусы, иначе только выбранный.
     */
    DeliveryPage list(DeliveryStatus status, int page, int size);
}
