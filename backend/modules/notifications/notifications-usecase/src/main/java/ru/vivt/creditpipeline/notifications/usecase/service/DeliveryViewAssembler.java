package ru.vivt.creditpipeline.notifications.usecase.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryView;

/**
 * Добавляет к заданиям outbox данные уведомления и адрес получателя. Чтение идёт
 * пакетами: страница админки — два запроса, а не по запросу на строку.
 */
@Component
class DeliveryViewAssembler {

    private final NotificationRepository notifications;
    private final UserDirectory users;

    DeliveryViewAssembler(NotificationRepository notifications, UserDirectory users) {
        this.notifications = notifications;
        this.users = users;
    }

    List<DeliveryView> assemble(List<NotificationDelivery> deliveries) {
        Map<Long, Notification> byId = notificationsById(deliveries);
        Map<Long, UserSummary> recipients = recipientsOf(byId.values());
        return deliveries.stream()
                .map(delivery -> view(delivery, notificationOrFail(delivery, byId), recipients))
                .toList();
    }

    DeliveryView assemble(NotificationDelivery delivery) {
        Notification notification =
                notifications.findById(delivery.notificationId()).orElseThrow(() -> notificationMissing(delivery));
        Map<Long, UserSummary> recipients = recipientsOf(List.of(notification));
        return view(delivery, notification, recipients);
    }

    private static Notification notificationOrFail(
            NotificationDelivery delivery, Map<Long, Notification> notifications) {
        Notification notification = notifications.get(delivery.notificationId());
        if (notification == null) {
            throw notificationMissing(delivery);
        }
        return notification;
    }

    private static IllegalStateException notificationMissing(NotificationDelivery delivery) {
        return new IllegalStateException(
                "Уведомление %d для доставки %d исчезло".formatted(delivery.notificationId(), delivery.id()));
    }

    private Map<Long, Notification> notificationsById(List<NotificationDelivery> deliveries) {
        List<Long> ids = deliveries.stream()
                .map(NotificationDelivery::notificationId)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return notifications.findAllByIds(ids).stream()
                .collect(Collectors.toMap(Notification::id, notification -> notification));
    }

    private Map<Long, UserSummary> recipientsOf(Collection<Notification> found) {
        List<Long> userIds = found.stream()
                .map(Notification::userId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return userIds.isEmpty() ? Map.of() : users.findAllByIds(userIds);
    }

    private static DeliveryView view(
            NotificationDelivery delivery, Notification notification, Map<Long, UserSummary> recipients) {
        UserSummary recipient = recipients.get(notification.userId());
        String email = recipient == null
                        || recipient.email() == null
                        || recipient.email().isBlank()
                ? null
                : recipient.email();
        return new DeliveryView(delivery, notification.type(), email);
    }
}
