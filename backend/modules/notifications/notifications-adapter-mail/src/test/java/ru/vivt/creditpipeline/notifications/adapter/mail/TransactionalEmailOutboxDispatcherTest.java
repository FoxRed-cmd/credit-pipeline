package ru.vivt.creditpipeline.notifications.adapter.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.notifications.adapter.mail.config.NotificationRelayProperties;
import ru.vivt.creditpipeline.notifications.domain.model.DeliveryStatus;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmail;
import ru.vivt.creditpipeline.notifications.domain.model.TransactionalEmailTemplate;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailRepository;
import ru.vivt.creditpipeline.notifications.usecase.port.out.TransactionalEmailSender;

/**
 * Отправка транзакционного outbox на шве {@code DispatchTransactionalEmails.dispatchBatch()}:
 * получатель берётся из задания (новый адрес ещё не в users), ошибка даёт паузу, шестая —
 * {@code DEAD}, сбой одного письма не останавливает пачку.
 */
class TransactionalEmailOutboxDispatcherTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 16, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);

    private final InMemoryRepository emails = new InMemoryRepository();
    private final FakeSender sender = new FakeSender();
    private TransactionalEmailOutboxDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new TransactionalEmailOutboxDispatcher(emails, sender, new NotificationRelayProperties(20), CLOCK);
    }

    @Test
    void sendsLetterToTheAddressFromTheTaskAndMarksItSent() {
        long id = emails.add(TransactionalEmail.pending(
                "new@example.com",
                TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION,
                Map.of("token", "token-value", "newEmail", "new@example.com"),
                NOW));

        int sent = dispatcher.dispatchBatch();

        assertThat(sent).isEqualTo(1);
        assertThat(sender.letters).singleElement().satisfies(letter -> {
            assertThat(letter.to()).isEqualTo("new@example.com");
            assertThat(letter.template()).isEqualTo(TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION);
            assertThat(letter.parameters()).containsEntry("token", "token-value");
        });
        assertThat(emails.steps).containsExactly("SENDING:" + id, "SENT:" + id);
        assertThat(emails.byId(id).status()).isEqualTo(DeliveryStatus.SENT);
    }

    @Test
    void failedSendSchedulesRetryInOneMinuteWithErrorText() {
        long id = emails.add(TransactionalEmail.pending(
                "new@example.com", TransactionalEmailTemplate.EMAIL_CHANGED_NOTICE, Map.of(), NOW));
        sender.fail();

        assertThat(dispatcher.dispatchBatch()).isZero();

        TransactionalEmail failed = emails.byId(id);
        assertThat(failed.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(failed.attempts()).isEqualTo(1);
        assertThat(failed.nextAttemptAt()).isEqualTo(NOW.plusMinutes(1));
        assertThat(failed.lastError()).contains("SMTP недоступен");
    }

    @Test
    void sixthFailureMarksTheLetterDead() {
        long id = emails.add(new TransactionalEmail(
                null,
                "new@example.com",
                TransactionalEmailTemplate.EMAIL_CHANGED_NOTICE,
                Map.of(),
                DeliveryStatus.FAILED,
                5,
                NOW,
                "SMTP недоступен",
                null,
                NOW));
        sender.fail();

        dispatcher.dispatchBatch();

        assertThat(emails.byId(id).status()).isEqualTo(DeliveryStatus.DEAD);
        assertThat(emails.byId(id).attempts()).isEqualTo(6);
    }

    @Test
    void failureOfOneLetterDoesNotStopTheNextOne() {
        long failing = emails.add(TransactionalEmail.pending(
                "broken@example.com", TransactionalEmailTemplate.EMAIL_CHANGE_CONFIRMATION, Map.of(), NOW));
        long healthy = emails.add(TransactionalEmail.pending(
                "ok@example.com", TransactionalEmailTemplate.EMAIL_CHANGED_NOTICE, Map.of(), NOW));
        sender.failFor("broken@example.com");

        assertThat(dispatcher.dispatchBatch()).isEqualTo(1);

        assertThat(emails.byId(failing).status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(emails.byId(healthy).status()).isEqualTo(DeliveryStatus.SENT);
    }

    private static final class FakeSender implements TransactionalEmailSender {

        private final List<TransactionalEmailLetter> letters = new ArrayList<>();
        private final List<String> failures = new ArrayList<>();

        void fail() {
            failures.add("*");
        }

        void failFor(String recipient) {
            failures.add(recipient);
        }

        @Override
        public void send(TransactionalEmailLetter letter) {
            if (failures.contains("*") || failures.contains(letter.to())) {
                throw new IllegalStateException("SMTP недоступен");
            }
            letters.add(letter);
        }
    }

    private static final class InMemoryRepository implements TransactionalEmailRepository {

        private final Map<Long, TransactionalEmail> saved = new LinkedHashMap<>();
        private final List<String> steps = new ArrayList<>();
        private long nextId = 1;

        long add(TransactionalEmail email) {
            long id = nextId++;
            saved.put(
                    id,
                    new TransactionalEmail(
                            id,
                            email.recipient(),
                            email.template(),
                            email.parameters(),
                            email.status(),
                            email.attempts(),
                            email.nextAttemptAt(),
                            email.lastError(),
                            email.sentAt(),
                            email.createdAt()));
            return id;
        }

        TransactionalEmail byId(long id) {
            return saved.get(id);
        }

        @Override
        public TransactionalEmail save(TransactionalEmail email) {
            return email;
        }

        @Override
        public List<TransactionalEmail> lockDueBatch(OffsetDateTime now, int batchSize) {
            return saved.values().stream()
                    .filter(email ->
                            email.status() == DeliveryStatus.PENDING || email.status() == DeliveryStatus.FAILED)
                    .filter(email -> !email.nextAttemptAt().isAfter(now))
                    .limit(batchSize)
                    .toList();
        }

        @Override
        public void markSending(long emailId) {
            steps.add("SENDING:" + emailId);
        }

        @Override
        public void markSent(long emailId, OffsetDateTime sentAt) {
            steps.add("SENT:" + emailId);
            TransactionalEmail email = saved.get(emailId);
            saved.put(emailId, with(email, DeliveryStatus.SENT, email.attempts(), null, sentAt));
        }

        @Override
        public void markFailed(long emailId, int attempts, OffsetDateTime nextAttemptAt, String lastError) {
            TransactionalEmail email = saved.get(emailId);
            saved.put(
                    emailId,
                    new TransactionalEmail(
                            email.id(),
                            email.recipient(),
                            email.template(),
                            email.parameters(),
                            DeliveryStatus.FAILED,
                            attempts,
                            nextAttemptAt,
                            lastError,
                            email.sentAt(),
                            email.createdAt()));
        }

        @Override
        public void markDead(long emailId, int attempts, String lastError) {
            TransactionalEmail email = saved.get(emailId);
            saved.put(
                    emailId,
                    new TransactionalEmail(
                            email.id(),
                            email.recipient(),
                            email.template(),
                            email.parameters(),
                            DeliveryStatus.DEAD,
                            attempts,
                            email.nextAttemptAt(),
                            lastError,
                            email.sentAt(),
                            email.createdAt()));
        }

        private static TransactionalEmail with(
                TransactionalEmail email, DeliveryStatus status, int attempts, String error, OffsetDateTime sentAt) {
            return new TransactionalEmail(
                    email.id(),
                    email.recipient(),
                    email.template(),
                    email.parameters(),
                    status,
                    attempts,
                    email.nextAttemptAt(),
                    error,
                    sentAt,
                    email.createdAt());
        }
    }
}
