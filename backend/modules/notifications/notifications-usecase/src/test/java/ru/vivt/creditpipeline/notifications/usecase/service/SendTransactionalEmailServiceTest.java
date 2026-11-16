package ru.vivt.creditpipeline.notifications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmail;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;
import ru.vivt.creditpipeline.notifications.usecase.command.SendTransactionalEmailCommand;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailRepository;

/** Транзакционное письмо: в outbox попадает готовое к отправке задание без строки уведомления. */
class SendTransactionalEmailServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 16, 9, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);

    private final InMemoryRepository emails = new InMemoryRepository();
    private final SendTransactionalEmailService service = new SendTransactionalEmailService(emails, CLOCK);

    @Test
    void queuesPendingEmailWithTemplateAndParameters() {
        service.send(new SendTransactionalEmailCommand(
                "new@example.com",
                TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION,
                Map.of("token", "token-value", "newEmail", "new@example.com")));

        assertThat(emails.saved).singleElement().satisfies(email -> {
            assertThat(email.recipient()).isEqualTo("new@example.com");
            assertThat(email.template()).isEqualTo(TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION);
            assertThat(email.parameters())
                    .containsEntry("token", "token-value")
                    .containsEntry("newEmail", "new@example.com");
            assertThat(email.status()).isEqualTo(DeliveryStatus.PENDING);
            assertThat(email.attempts()).isZero();
            assertThat(email.nextAttemptAt()).isEqualTo(NOW);
            assertThat(email.sentAt()).isNull();
            assertThat(email.createdAt()).isEqualTo(NOW);
        });
    }

    private static final class InMemoryRepository implements TransactionalEmailRepository {

        private final List<TransactionalEmail> saved = new ArrayList<>();

        @Override
        public TransactionalEmail save(TransactionalEmail email) {
            saved.add(email);
            return email;
        }

        @Override
        public List<TransactionalEmail> lockDueBatch(OffsetDateTime now, int batchSize) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markSending(long emailId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markSent(long emailId, OffsetDateTime sentAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markFailed(long emailId, int attempts, OffsetDateTime nextAttemptAt, String lastError) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markDead(long emailId, int attempts, String lastError) {
            throw new UnsupportedOperationException();
        }
    }
}
