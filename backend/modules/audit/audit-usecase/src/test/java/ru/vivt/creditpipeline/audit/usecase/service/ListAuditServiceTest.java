package ru.vivt.creditpipeline.audit.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;
import ru.vivt.creditpipeline.accounts.api.port.UserDirectory;
import ru.vivt.creditpipeline.audit.domain.model.AuditLogFilter;
import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;
import ru.vivt.creditpipeline.audit.usecase.port.out.AuditLogRepository;
import ru.vivt.creditpipeline.audit.usecase.query.AuditLogQuery;
import ru.vivt.creditpipeline.audit.usecase.result.AuditPage;
import ru.vivt.creditpipeline.audit.usecase.result.AuditRecordPage;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/** Чтение журнала для админки: фильтры, email автора и понятные ошибки ввода. */
class ListAuditServiceTest {

    private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-03-01T10:15:00Z");

    private final InMemoryAuditLog auditLog = new InMemoryAuditLog();
    private final InMemoryUserDirectory users = new InMemoryUserDirectory();

    private final ListAuditService service = new ListAuditService(auditLog, users);

    @Test
    void queryFiltersBecomeHalfOpenPeriodAndAction() {
        auditLog.page = new AuditRecordPage(List.of(record(1L, 7L, "LOGIN")), 1);

        AuditPage page = service.list(
                new AuditLogQuery(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5), null, "login"), 0, 20);

        assertThat(auditLog.lastFilter.from()).isEqualTo(OffsetDateTime.of(2026, 3, 1, 0, 0, 0, 0, ZoneOffset.UTC));
        assertThat(auditLog.lastFilter.to()).isEqualTo(OffsetDateTime.of(2026, 3, 6, 0, 0, 0, 0, ZoneOffset.UTC));
        assertThat(auditLog.lastFilter.action()).isEqualTo("LOGIN");
        assertThat(page.content()).singleElement().satisfies(entry -> {
            assertThat(entry.id()).isEqualTo(1L);
            assertThat(entry.action()).isEqualTo("LOGIN");
            assertThat(entry.createdAt()).isEqualTo(CREATED_AT);
        });
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(1);
    }

    @Test
    void emailFilterIsResolvedToUserAndShownInRows() {
        users.put(7L, "officer@example.com");
        auditLog.page = new AuditRecordPage(List.of(record(1L, 7L, "DECISION")), 1);

        AuditPage page = service.list(new AuditLogQuery(null, null, " OFFICER@example.com ", null), 0, 20);

        assertThat(auditLog.lastFilter.actorId()).isEqualTo(7L);
        assertThat(page.content().get(0).actorEmail()).isEqualTo("officer@example.com");
    }

    @Test
    void unknownAuthorEmailGivesEmptyPageWithoutQuery() {
        AuditPage page = service.list(new AuditLogQuery(null, null, "nobody@example.com", null), 0, 20);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalPages()).isZero();
        assertThat(auditLog.calls).isZero();
    }

    @Test
    void actorMissingFromUsersIsShownByIdAndNotAsSystem() {
        auditLog.page = new AuditRecordPage(List.of(record(2L, 99L, "SIGN")), 1);

        AuditPage page = service.list(new AuditLogQuery(null, null, null, null), 0, 20);

        assertThat(page.content().get(0).actorEmail()).isEqualTo("пользователь #99");
    }

    @Test
    void unknownActionIsValidationError() {
        assertThatThrownBy(() -> service.list(new AuditLogQuery(null, null, null, "SIGNED"), 0, 20))
                .isInstanceOf(FieldValidationException.class)
                .satisfies(error -> assertThat(((FieldValidationException) error).getFieldErrors())
                        .containsKey("action"));
        assertThat(auditLog.calls).isZero();
    }

    @Test
    void periodWithEndBeforeStartIsValidationError() {
        assertThatThrownBy(() -> service.list(
                        new AuditLogQuery(LocalDate.of(2026, 3, 5), LocalDate.of(2026, 3, 1), null, null), 0, 20))
                .isInstanceOf(FieldValidationException.class)
                .satisfies(error -> assertThat(((FieldValidationException) error).getFieldErrors())
                        .containsKey("createdTo"));
    }

    @Test
    void pageAndSizeAreClamped() {
        auditLog.page = new AuditRecordPage(List.of(), 0);

        AuditPage page = service.list(new AuditLogQuery(null, null, null, null), -2, 500);

        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(100);
        assertThat(auditLog.lastPage).isZero();
        assertThat(auditLog.lastSize).isEqualTo(100);
    }

    private static AuditRecord record(Long id, Long actorId, String action) {
        return new AuditRecord(id, actorId, action, "CreditApplication", 42L, Map.of("status", "APPROVED"), CREATED_AT);
    }

    private static final class InMemoryAuditLog implements AuditLogRepository {

        private AuditRecordPage page = new AuditRecordPage(List.of(), 0);
        private AuditLogFilter lastFilter;
        private int lastPage;
        private int lastSize;
        private int calls;

        @Override
        public void save(AuditRecord record) {
            throw new UnsupportedOperationException();
        }

        @Override
        public AuditRecordPage findPage(AuditLogFilter filter, int page, int size) {
            this.calls++;
            this.lastFilter = filter;
            this.lastPage = page;
            this.lastSize = size;
            return this.page;
        }
    }

    private static final class InMemoryUserDirectory implements UserDirectory {

        private final Map<Long, UserSummary> byId = new HashMap<>();

        void put(Long id, String email) {
            byId.put(id, new UserSummary(id, email));
        }

        @Override
        public Optional<UserSummary> findById(Long id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<UserSummary> findByEmail(String email) {
            return byId.values().stream()
                    .filter(user -> user.email().equalsIgnoreCase(email))
                    .findFirst();
        }

        @Override
        public Map<Long, UserSummary> findAllByIds(Collection<Long> ids) {
            Map<Long, UserSummary> result = new HashMap<>();
            ids.forEach(id -> Optional.ofNullable(byId.get(id)).ifPresent(user -> result.put(id, user)));
            return result;
        }
    }
}
