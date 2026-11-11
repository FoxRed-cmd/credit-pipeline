package ru.vivt.creditpipeline.notifications.usecase.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.port.in.ListNotifications;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;

/** Читает уведомления пользователя, новые первыми. */
@Service
@Transactional(readOnly = true)
public class ListNotificationsService implements ListNotifications {

    private final NotificationRepository notifications;

    public ListNotificationsService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Override
    public List<Notification> list(long userId) {
        return notifications.findByUserId(userId);
    }
}
