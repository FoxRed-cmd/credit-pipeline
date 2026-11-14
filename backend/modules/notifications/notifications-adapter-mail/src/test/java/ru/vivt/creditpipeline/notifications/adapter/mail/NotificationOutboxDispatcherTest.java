package ru.vivt.creditpipeline.notifications.adapter.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.NotificationRelayProperties;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryChannel;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.port.out.EmailSender;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.DeliveryRows;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

/**
 * Отправка outbox на шве {@code DispatchDeliveries.dispatchBatch()}: успех, ошибка SMTP с
 * паузой, потолок попыток, продолжение пачки после сбойного письма и получатель без адреса.
 */
class NotificationOutboxDispatcherTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 14, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);

    private final InMemoryDeliveryRepository deliveries = new InMemoryDeliveryRepository();
    private final InMemoryNotificationRepository notifications = new InMemoryNotificationRepository();
    private final InMemoryUserDirectory users = new InMemoryUserDirectory();
    private final FakeEmailSender sender = new FakeEmailSender();
    private NotificationOutboxDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new NotificationOutboxDispatcher(
                deliveries, notifications, users, sender, new NotificationRelayProperties(20), CLOCK);
        notifications.add(1L, 7L, 42L, NotificationType.DECISION_MADE, "Заявка одобрена", "Договор в карточке.");
        notifications.add(2L, 8L, 43L, NotificationType.DOCUMENTS_REQUESTED, "Нужны документы", "Загрузите паспорт.");
        users.add(7L, "client@example.com");
        users.add(8L, "other@example.com");
    }

    @Test
    void sendsPendingDeliveryToRecipientEmailAndMarksItSent() {
        deliveries.add(NotificationDelivery.pending(1L, DeliveryChannel.EMAIL, NOW));

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isEqualTo(1);
        assertThat(sender.letters)
                .containsExactly(new EmailSender.EmailLetter(
                        "client@example.com",
                        NotificationType.DECISION_MADE,
                        42L,
                        "Заявка одобрена",
                        "Договор в карточке."));
        assertThat(deliveries.steps).containsExactly("SENDING:1", "SENT:1");
        assertThat(deliveries.byId(1L).status()).isEqualTo(DeliveryStatus.SENT);
        assertThat(deliveries.byId(1L).sentAt()).isEqualTo(NOW);
    }

    @Test
    void failedSendKeepsBusinessDataAndSchedulesRetryInOneMinute() {
        deliveries.add(NotificationDelivery.pending(1L, DeliveryChannel.EMAIL, NOW));
        sender.failFor("client@example.com", "SMTP недоступен");

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isZero();
        NotificationDelivery failed = deliveries.byId(1L);
        assertThat(failed.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(failed.attempts()).isEqualTo(1);
        assertThat(failed.nextAttemptAt()).isEqualTo(NOW.plusMinutes(1));
        assertThat(failed.lastError()).contains("SMTP недоступен");
        assertThat(failed.sentAt()).isNull();
        assertThat(notifications.findById(1L)).isPresent();
    }

    @Test
    void sixthFailureMarksDeliveryDeadWithoutAnotherAttempt() {
        deliveries.add(new NotificationDelivery(
                1L, 1L, DeliveryChannel.EMAIL, DeliveryStatus.FAILED, 5, NOW, "SMTP недоступен", null, NOW));
        sender.failFor("client@example.com", "SMTP недоступен");

        dispatcher.dispatchBatch();

        NotificationDelivery dead = deliveries.byId(1L);
        assertThat(dead.status()).isEqualTo(DeliveryStatus.DEAD);
        assertThat(dead.attempts()).isEqualTo(6);
        assertThat(dead.lastError()).contains("SMTP недоступен");
    }

    @Test
    void failureOfOneLetterDoesNotStopTheRestOfTheBatch() {
        deliveries.add(NotificationDelivery.pending(1L, DeliveryChannel.EMAIL, NOW));
        deliveries.add(NotificationDelivery.pending(2L, DeliveryChannel.EMAIL, NOW));
        sender.failFor("client@example.com", "SMTP недоступен");

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isEqualTo(1);
        assertThat(deliveries.byId(1L).status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(deliveries.byId(2L).status()).isEqualTo(DeliveryStatus.SENT);
    }

    @Test
    void recipientWithoutEmailBecomesFailureInsteadOfCrashingTheBatch() {
        deliveries.add(NotificationDelivery.pending(2L, DeliveryChannel.EMAIL, NOW));
        users.remove(8L);

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isZero();
        assertThat(deliveries.byId(1L).status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(deliveries.byId(1L).lastError()).contains("электронной почты");
        assertThat(sender.letters).isEmpty();
    }

    private static final class FakeEmailSender implements EmailSender {

        private final List<EmailLetter> letters = new ArrayList<>();
        private final Map<String, String> failures = new LinkedHashMap<>();

        void failFor(String to, String message) {
            failures.put(to, message);
        }

        @Override
        public void send(EmailLetter letter) {
            String failure = failures.get(letter.to());
            if (failure != null) {
                throw new IllegalStateException(failure);
            }
            letters.add(letter);
        }
    }

    private static final class InMemoryNotificationRepository implements NotificationRepository {

        private final Map<Long, Notification> saved = new LinkedHashMap<>();

        void add(long id, long userId, Long applicationId, NotificationType type, String subject, String body) {
            saved.put(id, new Notification(id, userId, applicationId, type, subject, body, null, NOW));
        }

        @Override
        public Notification save(Notification notification) {
            saved.put(notification.id(), notification);
            return notification;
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

        void remove(long id) {
            users.remove(id);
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
            throw new UnsupportedOperationException();
        }
    }

    private static final class InMemoryDeliveryRepository implements NotificationDeliveryRepository {

        private final Map<Long, NotificationDelivery> saved = new LinkedHashMap<>();
        private final List<String> steps = new ArrayList<>();
        private long nextId = 1;

        void add(NotificationDelivery delivery) {
            long id = delivery.id() == null ? nextId++ : delivery.id();
            saved.put(id, withId(delivery, id));
        }

        NotificationDelivery byId(long id) {
            return saved.get(id);
        }

        @Override
        public NotificationDelivery save(NotificationDelivery delivery) {
            long id = nextId++;
            NotificationDelivery persisted = withId(delivery, id);
            saved.put(id, persisted);
            return persisted;
        }

        @Override
        public Optional<NotificationDelivery> findById(long id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<NotificationDelivery> lockDueBatch(OffsetDateTime now, int batchSize) {
            return saved.values().stream()
                    .filter(delivery ->
                            delivery.status() == DeliveryStatus.PENDING || delivery.status() == DeliveryStatus.FAILED)
                    .filter(delivery -> !delivery.nextAttemptAt().isAfter(now))
                    .limit(batchSize)
                    .toList();
        }

        @Override
        public void markSending(long deliveryId) {
            steps.add("SENDING:" + deliveryId);
            replace(deliveryId, DeliveryStatus.SENDING);
        }

        @Override
        public void markSent(long deliveryId, OffsetDateTime sentAt) {
            steps.add("SENT:" + deliveryId);
            NotificationDelivery delivery = saved.get(deliveryId);
            saved.put(
                    deliveryId,
                    new NotificationDelivery(
                            delivery.id(),
                            delivery.notificationId(),
                            delivery.channel(),
                            DeliveryStatus.SENT,
                            delivery.attempts(),
                            delivery.nextAttemptAt(),
                            null,
                            sentAt,
                            delivery.createdAt()));
        }

        @Override
        public void markFailed(long deliveryId, int attempts, OffsetDateTime nextAttemptAt, String lastError) {
            NotificationDelivery delivery = saved.get(deliveryId);
            saved.put(
                    deliveryId,
                    new NotificationDelivery(
                            delivery.id(),
                            delivery.notificationId(),
                            delivery.channel(),
                            DeliveryStatus.FAILED,
                            attempts,
                            nextAttemptAt,
                            lastError,
                            delivery.sentAt(),
                            delivery.createdAt()));
        }

        @Override
        public void markDead(long deliveryId, int attempts, String lastError) {
            NotificationDelivery delivery = saved.get(deliveryId);
            saved.put(
                    deliveryId,
                    new NotificationDelivery(
                            delivery.id(),
                            delivery.notificationId(),
                            delivery.channel(),
                            DeliveryStatus.DEAD,
                            attempts,
                            delivery.nextAttemptAt(),
                            lastError,
                            delivery.sentAt(),
                            delivery.createdAt()));
        }

        @Override
        public DeliveryRows findPage(DeliveryStatus status, int page, int size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public NotificationDelivery resetToPending(long deliveryId, OffsetDateTime now) {
            throw new UnsupportedOperationException();
        }

        private void replace(long deliveryId, DeliveryStatus status) {
            NotificationDelivery delivery = saved.get(deliveryId);
            saved.put(
                    deliveryId,
                    new NotificationDelivery(
                            delivery.id(),
                            delivery.notificationId(),
                            delivery.channel(),
                            status,
                            delivery.attempts(),
                            delivery.nextAttemptAt(),
                            delivery.lastError(),
                            delivery.sentAt(),
                            delivery.createdAt()));
        }

        private static NotificationDelivery withId(NotificationDelivery delivery, long id) {
            return new NotificationDelivery(
                    id,
                    delivery.notificationId(),
                    delivery.channel(),
                    delivery.status(),
                    delivery.attempts(),
                    delivery.nextAttemptAt(),
                    delivery.lastError(),
                    delivery.sentAt(),
                    delivery.createdAt());
        }
    }
}
