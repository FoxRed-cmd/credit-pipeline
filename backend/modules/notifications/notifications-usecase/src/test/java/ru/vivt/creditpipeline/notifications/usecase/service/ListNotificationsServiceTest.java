package ru.vivt.creditpipeline.notifications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;
import ru.vivt.creditpipeline.notifications.usecase.result.NotificationPage;

class ListNotificationsServiceTest {

    @Test
    void clampsNegativePageAndTooLargePageSize() {
        RecordingRepository repository = new RecordingRepository();
        new ListNotificationsService(repository).list(7L, -2, 500);

        assertThat(repository.page).isZero();
        assertThat(repository.size).isEqualTo(100);
    }

    @Test
    void keepsValidPageAndSize() {
        RecordingRepository repository = new RecordingRepository();
        new ListNotificationsService(repository).list(7L, 3, 15);

        assertThat(repository.page).isEqualTo(3);
        assertThat(repository.size()).isEqualTo(15);
    }

    private static final class RecordingRepository implements NotificationRepository {

        private int page = -1;
        private int size = -1;

        @Override
        public Notification save(Notification notification) {
            return notification;
        }

        @Override
        public java.util.Optional<Notification> findById(long id) {
            return java.util.Optional.empty();
        }

        @Override
        public List<Notification> findAllByIds(java.util.Collection<Long> ids) {
            return List.of();
        }

        @Override
        public NotificationPage findByUserId(long userId, int page, int size) {
            this.page = page;
            this.size = size;
            return new NotificationPage(List.of(), page, size, 0, 0);
        }

        int size() {
            return size;
        }
    }
}
