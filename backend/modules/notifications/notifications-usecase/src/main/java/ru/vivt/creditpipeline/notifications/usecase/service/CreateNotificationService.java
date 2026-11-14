package ru.vivt.creditpipeline.notifications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.event.NotificationCreatedEvent;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;

/**
 * Создаёт непрочитанное уведомление в транзакции вызывающего: слушатель доменного события
 * пишет строку вместе со сменой статуса, а сокет получает её только после коммита.
 */
@Service
@Transactional(propagation = Propagation.REQUIRED)
public class CreateNotificationService implements CreateNotification {

    private final NotificationRepository notifications;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public CreateNotificationService(
            NotificationRepository notifications, ApplicationEventPublisher events, Clock clock) {
        this.notifications = notifications;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public Notification create(CreateNotificationCommand command) {
        Notification saved = notifications.save(Notification.unread(
                command.userId(),
                command.applicationId(),
                command.type(),
                command.subject(),
                command.body(),
                OffsetDateTime.now(clock)));
        events.publishEvent(new NotificationCreatedEvent(saved));
        return saved;
    }
}
