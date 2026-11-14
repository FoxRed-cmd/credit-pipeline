package ru.vivt.creditpipeline.notifications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryChannel;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.error.DeliveryNotFoundException;
import ru.vivt.creditpipeline.notifications.usecase.error.DeliveryNotRetryableException;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryRows;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryView;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

class RetryDeliveryServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-14T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-14T12:00:00Z"), ZoneOffset.UTC);

    private final InMemoryDeliveryRepository deliveries = new InMemoryDeliveryRepository();
    private final InMemoryNotificationRepository notifications = new InMemoryNotificationRepository();
    private final InMemoryUserDirectory users = new InMemoryUserDirectory();
    private final RetryDeliveryService service =
            new RetryDeliveryService(deliveries, new DeliveryViewAssembler(notifications, users), CLOCK);

    @Test
    void resetsAttemptsAndReturnsRecipientAndType() {
        Notification notification = notifications.add(7L, NotificationType.DECISION_MADE);
        users.add(7L, "client@example.com");
        deliveries.add(new NotificationDelivery(
                11L, notification.id(), DeliveryChannel.EMAIL, DeliveryStatus.DEAD, 6, NOW, "SMTP", null, NOW));

        DeliveryView view = service.retry(11L);

        assertThat(view.delivery().status()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(view.delivery().attempts()).isZero();
        assertThat(view.delivery().lastError()).isNull();
        assertThat(view.delivery().nextAttemptAt()).isEqualTo(OffsetDateTime.now(CLOCK));
        assertThat(view.recipientEmail()).isEqualTo("client@example.com");
        assertThat(view.notificationType()).isEqualTo(NotificationType.DECISION_MADE);
    }

    @Test
    void rejectsSentAndUnknownDeliveries() {
        Notification notification = notifications.add(7L, NotificationType.STATUS_CHANGED);
        deliveries.add(new NotificationDelivery(
                11L, notification.id(), DeliveryChannel.EMAIL, DeliveryStatus.SENT, 1, NOW, null, NOW, NOW));

        assertThatThrownBy(() -> service.retry(11L)).isInstanceOf(DeliveryNotRetryableException.class);
        assertThatThrownBy(() -> service.retry(999L)).isInstanceOf(DeliveryNotFoundException.class);
    }

    private static final class InMemoryDeliveryRepository implements NotificationDeliveryRepository {

        private final Map<Long, NotificationDelivery> saved = new LinkedHashMap<>();

        void add(NotificationDelivery delivery) {
            saved.put(delivery.id(), delivery);
        }

        @Override
        public NotificationDelivery save(NotificationDelivery delivery) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<NotificationDelivery> findById(long id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public DeliveryRows findPage(DeliveryStatus status, int page, int size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<NotificationDelivery> lockDueBatch(OffsetDateTime now, int batchSize) {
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
            NotificationDelivery delivery = saved.get(deliveryId);
            NotificationDelivery reset = new NotificationDelivery(
                    delivery.id(),
                    delivery.notificationId(),
                    delivery.channel(),
                    DeliveryStatus.PENDING,
                    0,
                    now,
                    null,
                    null,
                    delivery.createdAt());
            saved.put(deliveryId, reset);
            return reset;
        }
    }

    private static final class InMemoryNotificationRepository implements NotificationRepository {

        private final Map<Long, Notification> saved = new LinkedHashMap<>();
        private long nextId = 1;

        Notification add(long userId, NotificationType type) {
            Notification notification = new Notification(nextId++, userId, 42L, type, "Тема", "Текст", null, NOW);
            saved.put(notification.id(), notification);
            return notification;
        }

        @Override
        public Notification save(Notification notification) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Notification> findById(long id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Notification> findAllByIds(Collection<Long> ids) {
            return saved.values().stream()
                    .filter(notification -> ids.contains(notification.id()))
                    .toList();
        }

        @Override
        public NotificationPage findByUserId(long userId, int page, int size) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class InMemoryUserDirectory implements UserDirectory {

        private final Map<Long, UserSummary> users = new LinkedHashMap<>();

        void add(long id, String email) {
            users.put(id, new UserSummary(id, email));
        }

        @Override
        public Optional<UserSummary> findById(Long id) {
            return Optional.ofNullable(users.get(id));
        }

        @Override
        public Optional<UserSummary> findByEmail(String email) {
            return users.values().stream()
                    .filter(user -> user.email().equals(email))
                    .findFirst();
        }

        @Override
        public Map<Long, UserSummary> findAllByIds(Collection<Long> ids) {
            Map<Long, UserSummary> found = new LinkedHashMap<>();
            ids.forEach(id -> {
                if (users.containsKey(id)) {
                    found.put(id, users.get(id));
                }
            });
            return found;
        }
    }
}
