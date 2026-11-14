package ru.vivt.creditpipeline.notifications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationType;
import ru.vivt.creditpipeline.notifications.usecase.error.NotificationNotFoundException;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

class MarkNotificationReadServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 14, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);

    private final InMemoryNotificationRepository notifications = new InMemoryNotificationRepository();
    private final MarkNotificationReadService service = new MarkNotificationReadService(notifications, CLOCK);

    @Test
    void marksOwnUnreadNotificationWithCurrentTime() {
        Notification unread = notifications.save(
                Notification.unread(7L, 42L, NotificationType.STATUS_CHANGED, "Статус", "Одобрено", NOW.minusHours(1)));

        service.markRead(7L, unread.id());

        assertThat(notifications.findById(unread.id()).orElseThrow().readAt()).isEqualTo(NOW);
    }

    @Test
    void repeatedMarkReadDoesNotMoveReadTime() {
        Notification read = notifications
                .save(Notification.unread(
                        7L, 42L, NotificationType.STATUS_CHANGED, "Статус", "Одобрено", NOW.minusHours(1)))
                .markRead(NOW.minusMinutes(5));
        notifications.save(read);

        service.markRead(7L, read.id());

        assertThat(notifications.findById(read.id()).orElseThrow().readAt()).isEqualTo(NOW.minusMinutes(5));
    }

    @Test
    void foreignOrMissingNotificationIsHiddenAsNotFound() {
        Notification foreign = notifications.save(
                Notification.unread(8L, 42L, NotificationType.STATUS_CHANGED, "Статус", "Одобрено", NOW));

        assertThatThrownBy(() -> service.markRead(7L, foreign.id())).isInstanceOf(NotificationNotFoundException.class);
        assertThatThrownBy(() -> service.markRead(7L, 999L)).isInstanceOf(NotificationNotFoundException.class);
    }

    private static final class InMemoryNotificationRepository implements NotificationRepository {

        private final List<Notification> saved = new ArrayList<>();

        @Override
        public Notification save(Notification notification) {
            if (notification.id() == null) {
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
            saved.replaceAll(existing -> existing.id().equals(notification.id()) ? notification : existing);
            return notification;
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
            return new NotificationPage(mine, page, size, mine.size(), 1);
        }
    }
}
