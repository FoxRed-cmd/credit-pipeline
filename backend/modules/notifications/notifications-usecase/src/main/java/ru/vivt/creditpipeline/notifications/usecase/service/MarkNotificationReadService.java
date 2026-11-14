package ru.vivt.creditpipeline.notifications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.error.NotificationNotFoundException;
import ru.vivt.creditpipeline.notifications.usecase.port.in.MarkNotificationRead;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;

/** Отмечает уведомление прочитанным только у его владельца. */
@Service
@Transactional
public class MarkNotificationReadService implements MarkNotificationRead {

    private final NotificationRepository notifications;
    private final Clock clock;

    public MarkNotificationReadService(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public void markRead(long userId, long notificationId) {
        Notification notification = notifications
                .findById(notificationId)
                .filter(found -> found.userId() == userId)
                .orElseThrow(NotificationNotFoundException::new);
        if (notification.isUnread()) {
            notifications.save(notification.markRead(OffsetDateTime.now(clock)));
        }
    }
}
