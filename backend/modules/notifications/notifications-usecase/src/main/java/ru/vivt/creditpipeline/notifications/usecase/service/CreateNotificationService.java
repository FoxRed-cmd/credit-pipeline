package ru.vivt.creditpipeline.notifications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryChannel;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.event.NotificationCreatedEvent;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;

/**
 * Создаёт непрочитанное уведомление в транзакции вызывающего: слушатель доменного события
 * пишет строку вместе со сменой статуса, а сокет получает её только после коммита.
 *
 * <p>Задание outbox на письмо пишется той же транзакцией (ADR 0011): откат бизнес-операции
 * не оставляет ни уведомления, ни доставки, а недоступность почты не трогает бизнес-операцию.
 */
@Service
@Transactional(propagation = Propagation.REQUIRED)
public class CreateNotificationService implements CreateNotification {

    private final NotificationRepository notifications;
    private final NotificationDeliveryRepository deliveries;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public CreateNotificationService(
            NotificationRepository notifications,
            NotificationDeliveryRepository deliveries,
            ApplicationEventPublisher events,
            Clock clock) {
        this.notifications = notifications;
        this.deliveries = deliveries;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public Notification create(CreateNotificationCommand command) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Notification saved = notifications.save(Notification.unread(
                command.userId(), command.applicationId(), command.type(), command.subject(), command.body(), now));
        deliveries.save(NotificationDelivery.pending(saved.id(), DeliveryChannel.EMAIL, now));
        events.publishEvent(new NotificationCreatedEvent(saved));
        return saved;
    }
}
