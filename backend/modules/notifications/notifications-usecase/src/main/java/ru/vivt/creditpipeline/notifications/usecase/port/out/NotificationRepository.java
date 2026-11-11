package ru.vivt.creditpipeline.notifications.usecase.port.out;

import java.util.List;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;

/** Хранилище уведомлений; реализуется persistence-адаптером. */
public interface NotificationRepository {

    /** Сохраняет новое уведомление и возвращает его с присвоенным идентификатором. */
    Notification save(Notification notification);

    /** Уведомления пользователя, новые первыми. */
    List<Notification> findByUserId(long userId);
}
