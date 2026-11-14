package ru.vivt.creditpipeline.notifications.adapter.mail;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.NotificationRelayProperties;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryRetryPolicy;
import ru.vivt.creditpipeline.notifications.domain.model.Notification;
import ru.vivt.creditpipeline.notifications.domain.model.NotificationDelivery;
import ru.vivt.creditpipeline.notifications.usecase.port.in.DispatchDeliveries;
import ru.vivt.creditpipeline.notifications.usecase.port.out.EmailSender;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationDeliveryRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.NotificationRepository;

/**
 * Забирает пачку готовых доставок, отправляет письма и фиксирует результат в одной
 * транзакции (ADR 0011). Пока держится блокировка строки, она переводится в {@code SENDING};
 * если процесс упадёт после отправки и до коммита, отметка откатится и письмо уйдёт повторно
 * — at-least-once. Ошибка SMTP не вылетает наружу: задание получает {@code FAILED} с паузой,
 * после шестой неудачи — {@code DEAD} до ручного повтора из админки.
 */
@Component
class NotificationOutboxDispatcher implements DispatchDeliveries {

    private static final int MAX_ERROR_LENGTH = 2000;

    private final NotificationDeliveryRepository deliveries;
    private final NotificationRepository notifications;
    private final UserDirectory users;
    private final EmailSender emailSender;
    private final NotificationRelayProperties properties;
    private final Clock clock;

    NotificationOutboxDispatcher(
            NotificationDeliveryRepository deliveries,
            NotificationRepository notifications,
            UserDirectory users,
            EmailSender emailSender,
            NotificationRelayProperties properties,
            Clock clock) {
        this.deliveries = deliveries;
        this.notifications = notifications;
        this.users = users;
        this.emailSender = emailSender;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int dispatchBatch() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<NotificationDelivery> batch = deliveries.lockDueBatch(now, properties.batchSize());
        int sent = 0;
        for (NotificationDelivery delivery : batch) {
            deliveries.markSending(delivery.id());
            try {
                emailSender.send(letterFor(delivery));
            } catch (RuntimeException failure) {
                recordFailure(delivery, now, failure);
                continue;
            }
            deliveries.markSent(delivery.id(), now);
            sent++;
        }
        return sent;
    }

    private EmailSender.EmailLetter letterFor(NotificationDelivery delivery) {
        Notification notification = notifications
                .findById(delivery.notificationId())
                .orElseThrow(
                        () -> new IllegalStateException("Уведомление %d исчезло".formatted(delivery.notificationId())));
        UserSummary recipient = users.findById(notification.userId())
                .filter(user -> user.email() != null && !user.email().isBlank())
                .orElseThrow(() -> new IllegalStateException(
                        "У получателя %d нет адреса электронной почты".formatted(notification.userId())));
        return new EmailSender.EmailLetter(
                recipient.email(),
                notification.type(),
                notification.applicationId(),
                notification.subject(),
                notification.body());
    }

    private void recordFailure(NotificationDelivery delivery, OffsetDateTime now, RuntimeException failure) {
        int attempts = delivery.attempts() + 1;
        String error = describe(failure);
        if (DeliveryRetryPolicy.exhausted(attempts)) {
            deliveries.markDead(delivery.id(), attempts, error);
            return;
        }
        deliveries.markFailed(delivery.id(), attempts, now.plus(DeliveryRetryPolicy.delayAfter(attempts)), error);
    }

    private static String describe(RuntimeException failure) {
        String message = failure.getMessage();
        String description = message == null
                ? failure.getClass().getSimpleName()
                : failure.getClass().getSimpleName() + ": " + message;
        return description.length() <= MAX_ERROR_LENGTH ? description : description.substring(0, MAX_ERROR_LENGTH);
    }
}
