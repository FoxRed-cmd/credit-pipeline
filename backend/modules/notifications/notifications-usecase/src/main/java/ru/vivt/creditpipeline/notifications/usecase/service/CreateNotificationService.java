package ru.vivt.creditpipeline.notifications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.in.CreateNotification;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;

/**
 * Создаёт непрочитанное уведомление в транзакции вызывающего: событие конвейера
 * обрабатывается синхронно, и уведомление коммитится вместе со сменой статуса
 * (ADR 0016).
 */
@Service
@Transactional(propagation = Propagation.REQUIRED)
public class CreateNotificationService implements CreateNotification {

    private final NotificationRepository notifications;
    private final Clock clock;

    public CreateNotificationService(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public Notification create(CreateNotificationCommand command) {
        return notifications.save(Notification.unread(
                command.userId(),
                command.applicationId(),
                command.type(),
                command.subject(),
                command.body(),
                OffsetDateTime.now(clock)));
    }
}
