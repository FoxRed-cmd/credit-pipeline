package ru.vivt.creditpipeline.applications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.event.ApplicationStatusChangedEvent;
import ru.vivt.creditpipeline.applications.api.model.EscalationOutcome;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.usecase.port.out.ApplicationRows;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.applications.usecase.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;

/**
 * Эскалация технического сбоя шага: системный переход {@code ESCALATE} из
 * {@code DOCUMENT_CHECK} и {@code SCORING}, причина без стектрейсов и ПД, идемпотентный
 * повтор активности.
 */
class ApplicationEscalationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-01T10:00:00Z"), ZoneOffset.UTC);
    private static final long APPLICATION_ID = 100L;
    private static final long CLIENT_ID = 10L;
    private static final String NUMBER = "КЗ-2026-000100";
    private static final String STEP = "runScoring";
    private static final String REASON = "Технический сбой шага runScoring: заявка переведена в очередь исключений";

    private final InMemoryApplications applications = new InMemoryApplications();
    private final RecordingHistory history = new RecordingHistory();
    private final List<Object> events = new ArrayList<>();
    private final List<AuditEntry> auditEntries = new ArrayList<>();

    private ApplicationEscalationService service;

    @BeforeEach
    void setUp() {
        service = new ApplicationEscalationService(applications, history, events::add, auditEntries::add, CLOCK);
    }

    @Test
    void scoringFailureMovesApplicationToUnderReviewAndRecordsTheReason() {
        applications.put(application(ApplicationStatus.SCORING));

        EscalationOutcome outcome = service.escalate(APPLICATION_ID, STEP);

        assertThat(outcome).isEqualTo(EscalationOutcome.ESCALATED);
        assertThat(applications.stored().status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(history.entries).singleElement().satisfies(entry -> {
            assertThat(entry.applicationId()).isEqualTo(APPLICATION_ID);
            assertThat(entry.from()).isEqualTo(ApplicationStatus.SCORING);
            assertThat(entry.to()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
            assertThat(entry.event()).isEqualTo("escalate");
            assertThat(entry.comment()).isEqualTo(REASON);
            assertThat(entry.changedByUserId()).isNull();
            assertThat(entry.changedByEmail()).isNull();
            assertThat(entry.changedAt()).isEqualTo(OffsetDateTime.now(CLOCK));
        });
        assertThat(auditEntries).singleElement().satisfies(entry -> {
            assertThat(entry.actorId()).isNull();
            assertThat(entry.action()).isEqualTo(AuditAction.STATUS_CHANGE);
            assertThat(entry.entityType()).isEqualTo("CreditApplication");
            assertThat(entry.entityId()).isEqualTo(APPLICATION_ID);
            assertThat(entry.details())
                    .containsEntry("from", "SCORING")
                    .containsEntry("to", "UNDER_REVIEW")
                    .containsEntry("event", "escalate")
                    .containsEntry("reason", REASON)
                    .containsEntry("actor", "система");
        });
        assertThat(events)
                .contains(new ApplicationStatusChangedEvent(
                        APPLICATION_ID,
                        CLIENT_ID,
                        NUMBER,
                        ApplicationStatus.UNDER_REVIEW.name(),
                        OffsetDateTime.now(CLOCK)));
    }

    @Test
    void documentCheckFailureMovesApplicationToUnderReview() {
        applications.put(application(ApplicationStatus.DOCUMENT_CHECK));

        EscalationOutcome outcome = service.escalate(APPLICATION_ID, "checkDocumentPackage");

        assertThat(outcome).isEqualTo(EscalationOutcome.ESCALATED);
        assertThat(applications.stored().status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(history.entries).singleElement().satisfies(entry -> {
            assertThat(entry.from()).isEqualTo(ApplicationStatus.DOCUMENT_CHECK);
            assertThat(entry.to()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
            assertThat(entry.comment())
                    .isEqualTo("Технический сбой шага checkDocumentPackage: заявка переведена в очередь исключений");
        });
    }

    @Test
    void repeatedEscalationAfterCommitDoesNotRepeatTheTransition() {
        applications.put(application(ApplicationStatus.UNDER_REVIEW));

        EscalationOutcome outcome = service.escalate(APPLICATION_ID, STEP);

        assertThat(outcome).isEqualTo(EscalationOutcome.ALREADY_ESCALATED);
        assertThat(applications.saved).isEmpty();
        assertThat(history.entries).isEmpty();
        assertThat(auditEntries).isEmpty();
        assertThat(events).isEmpty();
    }

    @Test
    void escalationOutsidePipelineStepsIsNotApplicable() {
        applications.put(application(ApplicationStatus.APPROVED));

        // Шаг мог закоммититься до сбоя ответа, а параллельное действие — увести статус
        // дальше: повтор эскалации не ошибка, а сигнал «ждать нечего».
        EscalationOutcome outcome = service.escalate(APPLICATION_ID, STEP);

        assertThat(outcome).isEqualTo(EscalationOutcome.NOT_APPLICABLE);
        assertThat(applications.saved).isEmpty();
        assertThat(history.entries).isEmpty();
        assertThat(auditEntries).isEmpty();
        assertThat(events).isEmpty();
    }

    @Test
    void blankStepIsRejected() {
        applications.put(application(ApplicationStatus.SCORING));

        assertThatThrownBy(() -> service.escalate(APPLICATION_ID, " ")).isInstanceOf(IllegalArgumentException.class);

        assertThat(applications.saved).isEmpty();
        assertThat(history.entries).isEmpty();
    }

    private static CreditApplication application(ApplicationStatus status) {
        return new CreditApplication(
                APPLICATION_ID,
                NUMBER,
                CLIENT_ID,
                new BigDecimal("450000.00"),
                36,
                "Ремонт квартиры",
                status,
                null,
                null,
                null,
                null,
                OffsetDateTime.now(CLOCK),
                OffsetDateTime.now(CLOCK),
                null,
                null,
                null,
                null);
    }

    private static final class InMemoryApplications implements CreditApplicationRepository {

        private final List<CreditApplication> saved = new ArrayList<>();
        private CreditApplication stored;

        private void put(CreditApplication application) {
            stored = application;
        }

        private CreditApplication stored() {
            return stored;
        }

        @Override
        public Optional<CreditApplication> findById(long id) {
            return stored != null && stored.id() == id ? Optional.of(stored) : Optional.empty();
        }

        @Override
        public CreditApplication save(CreditApplication application) {
            saved.add(application);
            stored = application;
            return application;
        }

        @Override
        public ApplicationRows find(ApplicationSearchCriteria criteria) {
            throw new AssertionError("Реестр в этом сценарии не запрашивается");
        }

        @Override
        public boolean hasIssuedSince(long clientId, OffsetDateTime since) {
            throw new AssertionError("Известность клиента в этом сценарии не проверяется");
        }

        @Override
        public boolean hasRejectedSince(long clientId, OffsetDateTime since) {
            throw new AssertionError("Известность клиента в этом сценарии не проверяется");
        }
    }

    private static final class RecordingHistory implements StatusHistoryRepository {

        private final List<StatusHistory> entries = new ArrayList<>();

        @Override
        public List<StatusHistory> findByApplicationId(long applicationId) {
            return entries;
        }

        @Override
        public StatusHistory append(StatusHistory entry) {
            entries.add(entry);
            return entry;
        }
    }
}
