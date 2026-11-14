package ru.vivt.creditpipeline.notifications.usecase.result;

import java.util.List;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;

/** Страница уведомлений пользователя: новые сверху, как в спецификации API. */
public record NotificationPage(List<Notification> content, int page, int size, long totalElements, int totalPages) {}
