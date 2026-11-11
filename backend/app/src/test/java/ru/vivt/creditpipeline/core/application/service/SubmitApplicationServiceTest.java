package ru.vivt.creditpipeline.core.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.BorrowerProfileRequiredException;
import ru.vivt.creditpipeline.core.application.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.core.application.port.out.ClientRepository;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.port.out.CurrentUserProvider;
import ru.vivt.creditpipeline.core.application.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.core.application.port.out.UserRepository;
import ru.vivt.creditpipeline.core.application.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;
import ru.vivt.creditpipeline.core.application.result.AuthenticatedUser;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.Client;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.EmploymentType;
import ru.vivt.creditpipeline.core.domain.model.IncomeConfirmation;
import ru.vivt.creditpipeline.core.domain.model.Role;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;
import ru.vivt.creditpipeline.core.domain.model.User;

/** Сценарий отправки заявки без Spring: порты подменены ручными фейками. */
class SubmitApplicationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-01T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID KEYCLOAK_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String EMAIL = "client@example.com";
    private static final long USER_ID = 1L;
    private static final long APPLICATION_ID = 100L;

    private final User user = new User(USER_ID, KEYCLOAK_ID, EMAIL, OffsetDateTime.now(CLOCK));
    private final Client client = new Client(
            10L, user, "Иванов", "Иван", null, LocalDate.of(1990, 1, 1), "+79990000000", "1234", "567890", null);
    private final InMemoryUsers users = new InMemoryUsers(user);
    private final InMemoryClients clients = new InMemoryClients(client);
    private final InMemoryApplications applications = new InMemoryApplications();
    private final InMemoryBorrowerProfiles borrowerProfiles = new InMemoryBorrowerProfiles();
    private final RecordingHistory history = new RecordingHistory();
    private final CurrentUserProvider currentUserProvider =
            () -> new AuthenticatedUser(KEYCLOAK_ID, EMAIL, Role.CLIENT);

    private SubmitApplicationService service;

    @BeforeEach
    void setUp() {
        CurrentUserService currentUserService = new CurrentUserService(users, currentUserProvider, CLOCK);
        ApplicationAccessService access = new ApplicationAccessService(applications);
        service = new SubmitApplicationService(
                currentUserService, access, clients, applications, borrowerProfiles, history, event -> {}, CLOCK);
    }

    @Test
    void submissionWithoutBorrowerProfileIsRejectedAndNothingIsSaved() {
        applications.put(draft(APPLICATION_ID));

        assertThatThrownBy(() -> service.submit(APPLICATION_ID)).isInstanceOf(BorrowerProfileRequiredException.class);

        assertThat(applications.saved).isEmpty();
        assertThat(history.entries).isEmpty();
    }

    @Test
    void submittedDraftMovesToSubmittedAndWritesHistory() {
        applications.put(draft(APPLICATION_ID));
        borrowerProfiles.put(borrowerProfile(APPLICATION_ID));

        CreditApplication result = service.submit(APPLICATION_ID);

        assertThat(result.status()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(result.submittedAt()).isEqualTo(OffsetDateTime.now(CLOCK));
        assertThat(history.entries).singleElement().satisfies(entry -> {
            assertThat(entry.applicationId()).isEqualTo(APPLICATION_ID);
            assertThat(entry.from()).isEqualTo(ApplicationStatus.DRAFT);
            assertThat(entry.to()).isEqualTo(ApplicationStatus.SUBMITTED);
            assertThat(entry.event()).isEqualTo("submit");
            assertThat(entry.changedByEmail()).isEqualTo(EMAIL);
        });
    }

    @Test
    void foreignApplicationLooksLikeNotFoundAndIsNotSaved() {
        CreditApplication foreign = new CreditApplication(
                APPLICATION_ID,
                "КЗ-2026-000100",
                new Client(
                        99L,
                        new User(99L, UUID.randomUUID(), "other@example.com", OffsetDateTime.now(CLOCK)),
                        "Петров",
                        "Пётр",
                        null,
                        LocalDate.of(1985, 5, 5),
                        "+79991111111",
                        "4321",
                        "098765",
                        null),
                new BigDecimal("450000.00"),
                36,
                "Ремонт квартиры",
                ApplicationStatus.DRAFT,
                null,
                OffsetDateTime.now(CLOCK),
                OffsetDateTime.now(CLOCK),
                null,
                null,
                null);
        applications.put(foreign);

        assertThatThrownBy(() -> service.submit(APPLICATION_ID)).isInstanceOf(ApplicationNotFoundException.class);

        assertThat(applications.saved).isEmpty();
        assertThat(history.entries).isEmpty();
    }

    private CreditApplication draft(long id) {
        return new CreditApplication(
                id,
                "КЗ-2026-000" + id,
                client,
                new BigDecimal("450000.00"),
                36,
                "Ремонт квартиры",
                ApplicationStatus.DRAFT,
                null,
                OffsetDateTime.now(CLOCK),
                OffsetDateTime.now(CLOCK),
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

    private static final class InMemoryUsers implements UserRepository {

        private final User user;

        private InMemoryUsers(User user) {
            this.user = user;
        }

        @Override
        public Optional<User> findByKeycloakId(UUID keycloakId) {
            return user.keycloakId().equals(keycloakId) ? Optional.of(user) : Optional.empty();
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return user.email().equals(email) ? Optional.of(user) : Optional.empty();
        }

        @Override
        public Optional<User> findById(Long id) {
            return user.id().equals(id) ? Optional.of(user) : Optional.empty();
        }

        @Override
        public User insertIfAbsent(UUID keycloakId, String email, OffsetDateTime createdAt) {
            throw new AssertionError("Пользователь уже существует");
        }

        @Override
        public void updateEmail(Long id, String email) {
            throw new AssertionError("Email не должен меняться");
        }
    }

    private static final class InMemoryClients implements ClientRepository {

        private final Client client;

        private InMemoryClients(Client client) {
            this.client = client;
        }

        @Override
        public Optional<Client> findByUserId(Long userId) {
            return client.user().id().equals(userId) ? Optional.of(client) : Optional.empty();
        }

        @Override
        public Optional<Client> findByPassport(String series, String number) {
            return Optional.empty();
        }

        @Override
        public Client save(Client candidate, Long userId) {
            throw new AssertionError("Профиль в этом сценарии не сохраняется");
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
        public ApplicationPage find(ApplicationSearchCriteria criteria) {
            throw new AssertionError("Реестр в этом сценарии не запрашивается");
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
