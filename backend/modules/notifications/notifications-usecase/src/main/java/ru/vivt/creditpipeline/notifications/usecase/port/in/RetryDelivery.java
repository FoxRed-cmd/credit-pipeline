package ru.vivt.creditpipeline.notifications.usecase.port.in;

import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;

/** Входной порт админки: ручная постановка неудавшейся доставки в очередь. */
public interface RetryDelivery {

    /** Сбрасывает счётчик попыток и возвращает задание, готовое к следующему проходу. */
    NotificationDelivery retry(long deliveryId);
}
