package ru.vivt.creditpipeline.notifications.usecase.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

/** Хранилище уведомлений; реализуется persistence-адаптером. */
public interface NotificationRepository {

    /** Сохраняет новое уведомление и возвращает его с присвоенным идентификатором. */
    Notification save(Notification notification);

    /** Находит уведомление по идентификатору без проверки владельца. */
    Optional<Notification> findById(long id);

    /** Уведомления пользователя, новые первыми. */
    NotificationPage findByUserId(long userId, int page, int size);
}
