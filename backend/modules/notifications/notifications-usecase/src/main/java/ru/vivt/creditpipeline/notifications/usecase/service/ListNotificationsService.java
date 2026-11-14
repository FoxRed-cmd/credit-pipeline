package ru.vivt.creditpipeline.notifications.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.usecase.port.in.ListNotifications;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

/** Читает уведомления пользователя, новые первыми. */
@Service
@Transactional(readOnly = true)
public class ListNotificationsService implements ListNotifications {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notifications;

    public ListNotificationsService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Override
    public NotificationPage list(long userId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return notifications.findByUserId(userId, safePage, safeSize);
    }
}
