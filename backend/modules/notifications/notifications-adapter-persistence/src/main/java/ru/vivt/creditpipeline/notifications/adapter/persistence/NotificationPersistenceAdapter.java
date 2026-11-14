package ru.vivt.creditpipeline.notifications.adapter.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.notifications.adapter.persistence.entity.NotificationEntity;
import ru.vivt.creditpipeline.notifications.adapter.persistence.mapper.NotificationPersistenceMapper;
import ru.vivt.creditpipeline.notifications.adapter.persistence.repository.NotificationJpaRepository;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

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
    public Optional<Notification> findById(long id) {
        return notifications.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Notification> findAllByIds(Collection<Long> ids) {
        return ids.isEmpty()
                ? List.of()
                : notifications.findAllById(ids).stream().map(mapper::toDomain).toList();
    }

    @Override
    public NotificationPage findByUserId(long userId, int page, int size) {
        Page<NotificationEntity> found = notifications.findPageByUserId(userId, PageRequest.of(page, size));
        return new NotificationPage(
                found.getContent().stream().map(mapper::toDomain).toList(),
                found.getNumber(),
                found.getSize(),
                found.getTotalElements(),
                found.getTotalPages());
    }
}
