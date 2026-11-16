package ru.vivt.creditpipeline.accounts.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.error.AccountNotFoundException;
import ru.vivt.creditpipeline.accounts.api.error.KeycloakUnavailableException;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.usecase.command.UpdateUserCommand;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/** Админское изменение учётной записи: Keycloak, локальный id и запись аудита. */
class UpdateUserServiceTest {

    private static final long ADMIN_ID = 1L;
    private static final long TARGET_ID = 2L;
    private static final UUID TARGET_KEYCLOAK_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-01-10T09:00:00Z");

    private final InMemoryUsers users = new InMemoryUsers();
    private final RecordingIdentityAdmin identity = new RecordingIdentityAdmin();
    private final List<AuditEntry> auditEntries = new ArrayList<>();
    private final CurrentUserQuery currentUser =
            () -> new CurrentUser(ADMIN_ID, UUID.randomUUID(), "admin@example.com", Role.ADMIN, null, null, null);
    private final AuditRecorder audit = auditEntries::add;

    private UpdateUserService service;

    @BeforeEach
    void setUp() {
        users.insertIfAbsent(TARGET_KEYCLOAK_ID, "client@example.com", CREATED_AT);
        identity.user = enabledUser(TARGET_KEYCLOAK_ID, "client@example.com", true, Role.CLIENT);
        service = new UpdateUserService(users, identity, currentUser, audit);
    }

    @Test
    void disablingAccountUpdatesKeycloakAndLeavesAuditTrail() {
        AdminUser updated = service.update(TARGET_ID, new UpdateUserCommand(false, null));

        assertThat(updated.enabled()).isFalse();
        assertThat(identity.lastEnabledId).isEqualTo(TARGET_KEYCLOAK_ID);
        assertThat(identity.lastEnabled).isFalse();
        assertThat(auditEntries).singleElement().satisfies(entry -> {
            assertThat(entry.actorId()).isEqualTo(ADMIN_ID);
            assertThat(entry.action()).isEqualTo(AuditAction.UPDATE);
            assertThat(entry.entityType()).isEqualTo("User");
            assertThat(entry.entityId()).isEqualTo(TARGET_ID);
            assertThat(entry.details()).containsEntry("enabled", false);
        });
    }

    @Test
    void changingRoleReplacesRealmRoleAndLeavesAuditTrail() {
        AdminUser updated = service.update(TARGET_ID, new UpdateUserCommand(null, Role.OFFICER));

        assertThat(updated.role()).isEqualTo(Role.OFFICER);
        assertThat(identity.lastRoleId).isEqualTo(TARGET_KEYCLOAK_ID);
        assertThat(identity.lastRole).isEqualTo(Role.OFFICER);
        assertThat(auditEntries).singleElement().satisfies(entry -> {
            assertThat(entry.action()).isEqualTo(AuditAction.UPDATE);
            assertThat(entry.details()).containsEntry("role", "OFFICER");
        });
    }

    @Test
    void unchangedRoleIsNotWrittenToKeycloakButAuditStillShowsTheRequest() {
        service.update(TARGET_ID, new UpdateUserCommand(true, Role.CLIENT));

        assertThat(identity.lastEnabledId).isNull();
        assertThat(identity.lastRoleId).isNull();
        assertThat(auditEntries).singleElement().satisfies(entry -> {
            assertThat(entry.details()).containsEntry("enabled", true).containsEntry("role", "CLIENT");
        });
    }

    @Test
    void emptyChangeIsRejectedBeforeKeycloak() {
        assertThatThrownBy(() -> service.update(TARGET_ID, new UpdateUserCommand(null, null)))
                .isInstanceOf(FieldValidationException.class);

        assertThat(identity.lastEnabledId).isNull();
        assertThat(identity.lastRoleId).isNull();
        assertThat(auditEntries).isEmpty();
    }

    @Test
    void unknownLocalAccountIsNotFound() {
        assertThatThrownBy(() -> service.update(999L, new UpdateUserCommand(false, null)))
                .isInstanceOf(AccountNotFoundException.class);
        assertThat(auditEntries).isEmpty();
    }

    @Test
    void accountMissingInKeycloakIsNotFound() {
        identity.user = null;

        assertThatThrownBy(() -> service.update(TARGET_ID, new UpdateUserCommand(false, null)))
                .isInstanceOf(AccountNotFoundException.class);
        assertThat(auditEntries).isEmpty();
    }

    @Test
    void failureAfterRoleChangeRestoresThePreviousRole() {
        identity.failureOnSetEnabled = new KeycloakUnavailableException("Keycloak недоступен", null);

        assertThatThrownBy(() -> service.update(TARGET_ID, new UpdateUserCommand(false, Role.OFFICER)))
                .isSameAs(identity.failureOnSetEnabled);
        assertThat(identity.assignedRoles)
                .as("компенсация возвращает прежнюю роль CLIENT после неудачного enabled")
                .containsExactly(Role.OFFICER, Role.CLIENT);
        assertThat(auditEntries).isEmpty();
    }

    @Test
    void serviceAccountIsNotEditableFromAdminUi() {
        identity.user = new IdentityUser(
                TARGET_KEYCLOAK_ID,
                "service-account-credit-pipeline-admin",
                null,
                null,
                null,
                true,
                Role.CLIENT,
                CREATED_AT,
                true);

        assertThatThrownBy(() -> service.update(TARGET_ID, new UpdateUserCommand(false, null)))
                .isInstanceOf(ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException.class);
        assertThat(identity.lastEnabledId).isNull();
        assertThat(auditEntries).isEmpty();
    }

    @Test
    void keycloakFailurePropagatesAndWritesNoAudit() {
        identity.failure = new KeycloakUnavailableException("Keycloak недоступен", new IllegalStateException());

        assertThatThrownBy(() -> service.update(TARGET_ID, new UpdateUserCommand(false, null)))
                .isSameAs(identity.failure);
        assertThat(auditEntries).isEmpty();
    }

    private static IdentityUser enabledUser(UUID id, String email, boolean enabled, Role role) {
        return new IdentityUser(id, email, email, "Клиент", "Клиентов", enabled, role, CREATED_AT);
    }

    private static final class RecordingIdentityAdmin implements IdentityAdmin {

        private IdentityUser user;
        private RuntimeException failure;
        private UUID lastEnabledId;
        private Boolean lastEnabled;
        private UUID lastRoleId;
        private Role lastRole;
        private final List<Role> assignedRoles = new ArrayList<>();
        private RuntimeException failureOnSetEnabled;

        @Override
        public IdentityUserPage findUsers(String search, int page, int size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<IdentityUser> findById(UUID keycloakId) {
            if (failure != null) {
                throw failure;
            }
            return Optional.ofNullable(user).filter(candidate -> candidate.id().equals(keycloakId));
        }

        @Override
        public void setEnabled(UUID keycloakId, boolean enabled) {
            if (failureOnSetEnabled != null) {
                throw failureOnSetEnabled;
            }
            if (failure != null) {
                throw failure;
            }
            this.lastEnabledId = keycloakId;
            this.lastEnabled = enabled;
            this.user = new IdentityUser(
                    user.id(),
                    user.username(),
                    user.email(),
                    user.firstName(),
                    user.lastName(),
                    enabled,
                    user.role(),
                    user.createdAt());
        }

        @Override
        public void updateNames(UUID keycloakId, String firstName, String lastName) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void changeEmail(UUID keycloakId, String newEmail) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean emailTaken(String email) {
            return false;
        }

        @Override
        public void assignRole(UUID keycloakId, Role role) {
            if (failure != null) {
                throw failure;
            }
            this.lastRoleId = keycloakId;
            this.lastRole = role;
            this.assignedRoles.add(role);
            this.user = new IdentityUser(
                    user.id(),
                    user.username(),
                    user.email(),
                    user.firstName(),
                    user.lastName(),
                    user.enabled(),
                    role,
                    user.createdAt());
        }
    }

    private static final class InMemoryUsers implements UserRepository {

        private final Map<UUID, User> byKeycloakId = new HashMap<>();
        private long sequence = 1;

        @Override
        public Optional<User> findByKeycloakId(UUID keycloakId) {
            return Optional.ofNullable(byKeycloakId.get(keycloakId));
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return byKeycloakId.values().stream()
                    .filter(user -> user.email().equals(email))
                    .findFirst();
        }

        @Override
        public Optional<User> findById(Long id) {
            return byKeycloakId.values().stream()
                    .filter(user -> user.id().equals(id))
                    .findFirst();
        }

        @Override
        public List<User> findAllByIds(Collection<Long> ids) {
            return byKeycloakId.values().stream()
                    .filter(user -> ids.contains(user.id()))
                    .toList();
        }

        @Override
        public User insertIfAbsent(UUID keycloakId, String email, OffsetDateTime createdAt) {
            return byKeycloakId.computeIfAbsent(keycloakId, id -> new User(++sequence, id, email, createdAt));
        }

        @Override
        public void updateEmail(Long id, String email) {
            findById(id)
                    .ifPresent(user -> byKeycloakId.put(
                            user.keycloakId(), new User(user.id(), user.keycloakId(), email, user.createdAt())));
        }
    }
}
