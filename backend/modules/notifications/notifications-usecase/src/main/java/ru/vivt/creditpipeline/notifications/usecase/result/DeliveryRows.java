package ru.vivt.creditpipeline.notifications.usecase.result;

import java.util.List;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;

/** Сырая страница outbox до выполнения запросов к уведомлениям и справочнику. */
public record DeliveryRows(
        List<NotificationDelivery> content, int page, int size, long totalElements, int totalPages) {}
