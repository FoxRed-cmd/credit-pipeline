package ru.vivt.creditpipeline.notifications.usecase.command;

import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;

/** Данные нового уведомления; время создания и признак прочтения ставит сценарий. */
public record CreateNotificationCommand(
        long userId, Long applicationId, NotificationType type, String subject, String body) {}
