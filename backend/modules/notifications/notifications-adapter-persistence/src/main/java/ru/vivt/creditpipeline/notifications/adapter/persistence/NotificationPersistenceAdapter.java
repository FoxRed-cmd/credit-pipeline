package ru.vivt.creditpipeline.notifications.adapter.persistence;

import java.util.List;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationEntity;
import ru.vivt.creditpipeline.notifications.adapter.persistence.mapper.NotificationPersistenceMapper;
import ru.vivt.creditpipeline.notifications.adapter.persistence.repository.NotificationJpaRepository;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;

/** JPA-реализация порта уведомлений: схема {@code notifications}, сущность не выходит наружу. */
@Component
class NotificationPersistenceAdapter implements NotificationRepository {

    private final NotificationJpaRepository notifications;
    private final NotificationPersistenceMapper mapper;

    NotificationPersistenceAdapter(NotificationJpaRepository notifications, NotificationPersistenceMapper mapper) {
        this.notifications = notifications;
        this.mapper = mapper;
    }

    @Override
    public Notification save(Notification notification) {
        NotificationEntity saved = notifications.saveAndFlush(mapper.toEntity(notification));
        return mapper.toDomain(saved);
    }

    @Override
    public List<Notification> findByUserId(long userId) {
        return notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(mapper::toDomain)
                .toList();
    }
}
