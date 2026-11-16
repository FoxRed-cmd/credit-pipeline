package ru.vivt.creditpipeline.notifications.adapter.mail;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.NotificationRelayProperties;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmail;
import ru.vivt.creditpipeline.notifications.usecase.port.in.DispatchTransactionalEmails;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailSender;

/**
 * Отправляет пачку транзакционных писем и фиксирует результат в одной транзакции (ADR 0011).
 * Политика повторов общая с доставками уведомлений: пауза растёт, шестая неудача делает
 * задание {@code DEAD}. Получатель берётся из самого задания: письмо о подтверждении идёт на
 * новый адрес, которого ещё нет в {@code accounts.users} (ADR 0023).
 */
@Component
class TransactionalEmailOutboxDispatcher implements DispatchTransactionalEmails {

    private final TransactionalEmailRepository emails;
    private final TransactionalEmailSender emailSender;
    private final NotificationRelayProperties properties;
    private final Clock clock;

    TransactionalEmailOutboxDispatcher(
            TransactionalEmailRepository emails,
            TransactionalEmailSender emailSender,
            NotificationRelayProperties properties,
            Clock clock) {
        this.emails = emails;
        this.emailSender = emailSender;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int dispatchBatch() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<TransactionalEmail> batch = emails.lockDueBatch(now, properties.batchSize());
        int sent = 0;
        for (TransactionalEmail email : batch) {
            emails.markSending(email.id());
            try {
                emailSender.send(new TransactionalEmailSender.TransactionalEmailLetter(
                        email.recipient(), email.template(), email.parameters()));
            } catch (RuntimeException failure) {
                recordFailure(email, now, failure);
                continue;
            }
            emails.markSent(email.id(), now);
            sent++;
        }
        return sent;
    }

    private void recordFailure(TransactionalEmail email, OffsetDateTime now, RuntimeException failure) {
        DeliveryRetryBookkeeping.Failure result = DeliveryRetryBookkeeping.decide(now, email.attempts(), failure);
        if (result.exhausted()) {
            emails.markDead(email.id(), result.attempts(), result.lastError());
            return;
        }
        emails.markFailed(email.id(), result.attempts(), result.nextAttemptAt(), result.lastError());
    }
}
