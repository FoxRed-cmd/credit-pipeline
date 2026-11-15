package ru.vivt.creditpipeline.applications.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.BorrowerProfileRequiredException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationStatusChangedEvent;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentPackage;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.EmploymentType;
import ru.vivt.creditpipeline.applications.domain.model.IncomeConfirmation;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.usecase.port.out.ApplicationRows;
import ru.vivt.creditpipeline.applications.usecase.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.applications.usecase.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;

/** Сценарий отправки заявки без Spring: порты подменены ручными фейками. */
class SubmitApplicationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-01T10:00:00Z"), ZoneOffset.UTC);
    private static final String EMAIL = "client@example.com";
    private static final long USER_ID = 1L;
    private static final long CLIENT_ID = 10L;
    private static final long APPLICATION_ID = 100L;

    private final CurrentUserQuery currentUserQuery = () -> new CurrentUser(USER_ID, EMAIL, Role.CLIENT, null);
    private final ClientProfile client = new ClientProfile(
            CLIENT_ID,
            USER_ID,
            EMAIL,
            "Иванов",
            "Иван",
            null,
            LocalDate.of(1990, 1, 1),
            "+79990000000",
            "1234",
            "567890",
            "**** 567890",
            null);
    private final InMemoryClients clients = new InMemoryClients(client);
    private final InMemoryApplications applications = new InMemoryApplications();
    private final InMemoryBorrowerProfiles borrowerProfiles = new InMemoryBorrowerProfiles();
    private final RecordingHistory history = new RecordingHistory();
    private final List<Object> events = new ArrayList<>();
    private final List<AuditEntry> auditEntries = new ArrayList<>();
    private final ApplicationDocumentPackage documentPackage = applicationId -> List.of();

    private SubmitApplicationService service;

    @BeforeEach
    void setUp() {
        ApplicationAccessService access = new ApplicationAccessService(applications, clients);
        service = new SubmitApplicationService(
                currentUserQuery,
                access,
                clients,
                applications,
                borrowerProfiles,
                history,
                events::add,
                documentPackage,
                auditEntries::add,
                CLOCK);
    }

    @Test
    void submissionWithoutBorrowerProfileIsRejectedAndNothingIsSaved() {
        applications.put(draft(APPLICATION_ID, CLIENT_ID));

        assertThatThrownBy(() -> service.submit(APPLICATION_ID)).isInstanceOf(BorrowerProfileRequiredException.class);

        assertThat(applications.saved).isEmpty();
        assertThat(history.entries).isEmpty();
    }

    @Test
    void submittedDraftMovesToSubmittedAndWritesHistory() {
        applications.put(draft(APPLICATION_ID, CLIENT_ID));
        borrowerProfiles.put(borrowerProfile(APPLICATION_ID));

        CreditApplication result = service.submit(APPLICATION_ID);

        assertThat(result.status()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(result.submittedAt()).isEqualTo(OffsetDateTime.now(CLOCK));
        assertThat(events)
                .contains(new ApplicationStatusChangedEvent(
                        APPLICATION_ID,
                        CLIENT_ID,
                        result.number(),
                        ApplicationStatus.SUBMITTED.name(),
                        OffsetDateTime.now(CLOCK)));
        assertThat(auditEntries).singleElement().satisfies(entry -> {
            assertThat(entry.actorId()).isEqualTo(USER_ID);
            assertThat(entry.action()).isEqualTo(AuditAction.STATUS_CHANGE);
            assertThat(entry.entityType()).isEqualTo("CreditApplication");
            assertThat(entry.entityId()).isEqualTo(APPLICATION_ID);
            assertThat(entry.details()).containsEntry("from", "DRAFT").containsEntry("to", "SUBMITTED");
        });
        assertThat(history.entries).singleElement().satisfies(entry -> {
            assertThat(entry.applicationId()).isEqualTo(APPLICATION_ID);
            assertThat(entry.from()).isEqualTo(ApplicationStatus.DRAFT);
            assertThat(entry.to()).isEqualTo(ApplicationStatus.SUBMITTED);
            assertThat(entry.event()).isEqualTo("submit");
            assertThat(entry.changedByUserId()).isEqualTo(USER_ID);
            assertThat(entry.changedByEmail()).isEqualTo(EMAIL);
        });
    }

    @Test
    void foreignApplicationLooksLikeNotFoundAndIsNotSaved() {
        applications.put(draft(APPLICATION_ID, 99L));

        assertThatThrownBy(() -> service.submit(APPLICATION_ID)).isInstanceOf(ApplicationNotFoundException.class);

        assertThat(applications.saved).isEmpty();
        assertThat(history.entries).isEmpty();
    }

    private CreditApplication draft(long id, long clientId) {
        return new CreditApplication(
                id,
                "КЗ-2026-000" + id,
                clientId,
                new BigDecimal("450000.00"),
                36,
                "Ремонт квартиры",
                ApplicationStatus.DRAFT,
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

    private BorrowerProfile borrowerProfile(long applicationId) {
        return new BorrowerProfile(
                20L,
                applicationId,
                new BigDecimal("85000.00"),
                IncomeConfirmation.CERTIFICATE,
                EmploymentType.PERMANENT,
                LocalDate.of(2021, 3, 1),
                new BigDecimal("12000.00"),
                OffsetDateTime.now(CLOCK));
    }

    private static final class InMemoryClients implements ClientDirectory {

        private final ClientProfile client;

        private InMemoryClients(ClientProfile client) {
            this.client = client;
        }

        @Override
        public Optional<ClientProfile> findByUserId(Long userId) {
            return client != null && client.userId().equals(userId) ? Optional.of(client) : Optional.empty();
        }

        @Override
        public Optional<ClientProfile> findById(Long clientId) {
            return client != null && client.id().equals(clientId) ? Optional.of(client) : Optional.empty();
        }

        @Override
        public Map<Long, ClientProfile> findAllByIds(Collection<Long> clientIds) {
            return client == null || !clientIds.contains(client.id()) ? Map.of() : Map.of(client.id(), client);
        }

        @Override
        public List<Long> findIdsByLastNameContaining(String fragment) {
            return client == null || !client.lastName().toLowerCase().contains(fragment.toLowerCase())
                    ? List.of()
                    : List.of(client.id());
        }

        @Override
        public Optional<Long> findClientIdByUserId(Long userId) {
            return findByUserId(userId).map(ClientProfile::id);
        }
    }

    private static final class InMemoryApplications implements CreditApplicationRepository {

        private final Map<Long, CreditApplication> storage = new HashMap<>();
        private final List<CreditApplication> saved = new ArrayList<>();

        private void put(CreditApplication application) {
            storage.put(application.id(), application);
        }

        @Override
        public Optional<CreditApplication> findById(long id) {
            return Optional.ofNullable(storage.get(id));
        }

        @Override
        public CreditApplication save(CreditApplication application) {
            saved.add(application);
            storage.put(application.id(), application);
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

    private static final class InMemoryBorrowerProfiles implements BorrowerProfileRepository {

        private final Map<Long, BorrowerProfile> storage = new HashMap<>();

        private void put(BorrowerProfile profile) {
            storage.put(profile.applicationId(), profile);
        }

        @Override
        public Optional<BorrowerProfile> findByApplicationId(long applicationId) {
            return Optional.ofNullable(storage.get(applicationId));
        }

        @Override
        public Set<Long> findApplicationIdsWithProfile(Collection<Long> applicationIds) {
            return storage.keySet().stream().filter(applicationIds::contains).collect(Collectors.toSet());
        }

        @Override
        public BorrowerProfile save(BorrowerProfile profile) {
            storage.put(profile.applicationId(), profile);
            return profile;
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
