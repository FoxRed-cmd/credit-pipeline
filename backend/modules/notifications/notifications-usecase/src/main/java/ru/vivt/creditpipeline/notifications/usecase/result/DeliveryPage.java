package ru.vivt.creditpipeline.notifications.usecase.result;

import java.util.List;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;

/** Страница доставок для админки; новые сверху, как остальные списки API. */
public record DeliveryPage(
        List<NotificationDelivery> content, int page, int size, long totalElements, int totalPages) {}
