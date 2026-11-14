package ru.vivt.creditpipeline.notifications.usecase.port.in;

import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryPage;

/** Входной порт админки: страница доставок с состоянием и последней ошибкой. */
public interface ListDeliveries {

    /** Доставки, новые сверху; страница нумеруется с нуля. */
    DeliveryPage list(int page, int size);
}
