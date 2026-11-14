package ru.vivt.creditpipeline.notifications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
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
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryPage;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryRows;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

class ListDeliveriesServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-14T10:00:00Z");

    private final InMemoryDeliveryRepository deliveries = new InMemoryDeliveryRepository();
    private final InMemoryNotificationRepository notifications = new InMemoryNotificationRepository();
    private final InMemoryUserDirectory users = new InMemoryUserDirectory();
    private final ListDeliveriesService service =
            new ListDeliveriesService(deliveries, new DeliveryViewAssembler(notifications, users));

    @Test
    void forwardsStatusFilterAndClampsPage() {
        deliveries.rows = List.of();

        service.list(DeliveryStatus.FAILED, -3, 500);

        assertThat(deliveries.status).isEqualTo(DeliveryStatus.FAILED);
        assertThat(deliveries.page).isZero();
        assertThat(deliveries.size).isEqualTo(100);
    }

    @Test
    void keepsMissingStatusAsNoFilter() {
        service.list(null, 2, 15);

        assertThat(deliveries.status).isNull();
        assertThat(deliveries.page).isEqualTo(2);
        assertThat(deliveries.size).isEqualTo(15);
    }

    @Test
    void addsRecipientEmailAndLetterTypeToEachRow() {
        Notification notification = notifications.add(7L, NotificationType.CONTRACT_READY, "Договор готов");
        users.add(7L, "client@example.com");
        deliveries.rows = List.of(delivery(1L, notification.id(), DeliveryStatus.FAILED));

        DeliveryPage page = service.list(null, 0, 20);

        assertThat(page.content()).singleElement().satisfies(view -> {
            assertThat(view.delivery().id()).isEqualTo(1L);
            assertThat(view.notificationType()).isEqualTo(NotificationType.CONTRACT_READY);
            assertThat(view.recipientEmail()).isEqualTo("client@example.com");
        });
    }

    @Test
    void fallsBackToUserIdWhenAccountIsMissing() {
        Notification notification = notifications.add(9L, NotificationType.STATUS_CHANGED, "Статус");
        deliveries.rows = List.of(delivery(1L, notification.id(), DeliveryStatus.DEAD));

        DeliveryPage page = service.list(DeliveryStatus.DEAD, 0, 20);

        assertThat(page.content()).singleElement().satisfies(view -> {
            assertThat(view.recipientEmail()).isEqualTo("пользователь #9");
            assertThat(view.notificationType()).isEqualTo(NotificationType.STATUS_CHANGED);
        });
    }

    private static NotificationDelivery delivery(long id, long notificationId, DeliveryStatus status) {
        return new NotificationDelivery(id, notificationId, DeliveryChannel.EMAIL, status, 1, NOW, "SMTP", null, NOW);
    }

    private static final class InMemoryDeliveryRepository implements NotificationDeliveryRepository {

        private List<NotificationDelivery> rows = List.of();
        private DeliveryStatus status;
        private int page;
        private int size;

        @Override
        public NotificationDelivery save(NotificationDelivery delivery) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<NotificationDelivery> findById(long id) {
            return rows.stream().filter(delivery -> delivery.id() == id).findFirst();
        }

        @Override
        public DeliveryRows findPage(DeliveryStatus status, int page, int size) {
            this.status = status;
            this.page = page;
            this.size = size;
            return new DeliveryRows(rows, page, size, rows.size(), 1);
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
            throw new UnsupportedOperationException();
        }
    }

    private static final class InMemoryNotificationRepository implements NotificationRepository {

        private final Map<Long, Notification> saved = new LinkedHashMap<>();
        private long nextId = 1;

        Notification add(long userId, NotificationType type, String subject) {
            Notification notification = new Notification(nextId++, userId, 42L, type, subject, "Текст", null, NOW);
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
