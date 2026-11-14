package ru.vivt.creditpipeline.notifications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryChannel;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.command.CreateNotificationCommand;
import ru.vivt.creditpipeline.notifications.usecase.event.NotificationCreatedEvent;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryRows;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

class CreateNotificationServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 11, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);

    private final InMemoryNotificationRepository notifications = new InMemoryNotificationRepository();
    private final InMemoryDeliveryRepository deliveries = new InMemoryDeliveryRepository();
    private final List<Object> published = new ArrayList<>();
    private final ApplicationEventPublisher events = published::add;
    private final CreateNotificationService service =
            new CreateNotificationService(notifications, deliveries, events, CLOCK);

    @Test
    void createsUnreadNotificationOfRequestedTypeAtCurrentTime() {
        Notification created = service.create(new CreateNotificationCommand(
                7L, 42L, NotificationType.DOCUMENTS_REQUESTED, "Нужны документы", "Загрузите паспорт."));

        assertThat(created.id()).isEqualTo(1L);
        assertThat(created.userId()).isEqualTo(7L);
        assertThat(created.applicationId()).isEqualTo(42L);
        assertThat(created.type()).isEqualTo(NotificationType.DOCUMENTS_REQUESTED);
        assertThat(created.subject()).isEqualTo("Нужны документы");
        assertThat(created.body()).isEqualTo("Загрузите паспорт.");
        assertThat(created.readAt()).isNull();
        assertThat(created.createdAt()).isEqualTo(NOW);
        assertThat(notifications.saved).singleElement().isSameAs(created);
    }

    @Test
    void queuesEmailDeliveryPendingTogetherWithNotification() {
        Notification created = service.create(new CreateNotificationCommand(
                7L, 42L, NotificationType.CONTRACT_READY, "Договор готов", "Откройте карточку заявки."));

        assertThat(deliveries.saved).singleElement().satisfies(delivery -> {
            assertThat(delivery.notificationId()).isEqualTo(created.id());
            assertThat(delivery.channel()).isEqualTo(DeliveryChannel.EMAIL);
            assertThat(delivery.status()).isEqualTo(DeliveryStatus.PENDING);
            assertThat(delivery.attempts()).isZero();
            assertThat(delivery.nextAttemptAt()).isEqualTo(NOW);
            assertThat(delivery.lastError()).isNull();
            assertThat(delivery.sentAt()).isNull();
            assertThat(delivery.createdAt()).isEqualTo(NOW);
        });
    }

    @Test
    void publishesCreatedEventAfterSaving() {
        Notification created = service.create(new CreateNotificationCommand(
                7L, 42L, NotificationType.STATUS_CHANGED, "Статус изменён", "Заявка одобрена."));

        assertThat(published).singleElement().isEqualTo(new NotificationCreatedEvent(created));
    }

    private static final class InMemoryNotificationRepository implements NotificationRepository {

        private final List<Notification> saved = new ArrayList<>();

        @Override
        public Notification save(Notification notification) {
            Notification persisted = new Notification(
                    (long) saved.size() + 1,
                    notification.userId(),
                    notification.applicationId(),
                    notification.type(),
                    notification.subject(),
                    notification.body(),
                    notification.readAt(),
                    notification.createdAt());
            saved.add(persisted);
            return persisted;
        }

        @Override
        public Optional<Notification> findById(long id) {
            return saved.stream()
                    .filter(notification -> notification.id() == id)
                    .findFirst();
        }

        @Override
        public List<Notification> findAllByIds(java.util.Collection<Long> ids) {
            return saved.stream()
                    .filter(notification -> ids.contains(notification.id()))
                    .toList();
        }

        @Override
        public NotificationPage findByUserId(long userId, int page, int size) {
            List<Notification> mine = saved.stream()
                    .filter(notification -> notification.userId() == userId)
                    .toList();
            int from = Math.min(page * size, mine.size());
            int to = Math.min(from + size, mine.size());
            return new NotificationPage(
                    mine.subList(from, to), page, size, mine.size(), (int) Math.ceil((double) mine.size() / size));
        }
    }

    private static final class InMemoryDeliveryRepository implements NotificationDeliveryRepository {

        private final List<NotificationDelivery> saved = new ArrayList<>();

        @Override
        public NotificationDelivery save(NotificationDelivery delivery) {
            NotificationDelivery persisted = new NotificationDelivery(
                    (long) saved.size() + 1,
                    delivery.notificationId(),
                    delivery.channel(),
                    delivery.status(),
                    delivery.attempts(),
                    delivery.nextAttemptAt(),
                    delivery.lastError(),
                    delivery.sentAt(),
                    delivery.createdAt());
            saved.add(persisted);
            return persisted;
        }

        @Override
        public Optional<NotificationDelivery> findById(long id) {
            return saved.stream().filter(delivery -> delivery.id() == id).findFirst();
        }

        @Override
        public List<NotificationDelivery> lockDueBatch(OffsetDateTime now, int batchSize) {
            return List.of();
        }

        @Override
        public DeliveryRows findPage(DeliveryStatus status, int page, int size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markSending(long deliveryId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markSent(long deliveryId, OffsetDateTime sentAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markFailed(long deliveryId, int attempts, OffsetDateTime nextAttemptAt, String lastError) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markDead(long deliveryId, int attempts, String lastError) {
            throw new UnsupportedOperationException();
        }

        @Override
        public NotificationDelivery resetToPending(long deliveryId, OffsetDateTime now) {
            throw new UnsupportedOperationException();
        }
    }
}
