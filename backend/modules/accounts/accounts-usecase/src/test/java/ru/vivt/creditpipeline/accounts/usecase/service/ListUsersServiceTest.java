package ru.vivt.creditpipeline.accounts.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUserPage;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;

/** Админский справочник: страница приходит из Keycloak, локальный профиль создаётся лениво. */
class ListUsersServiceTest {

    private static final UUID ADMIN_KEYCLOAK_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID CLIENT_KEYCLOAK_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-01-10T09:00:00Z");

    private final InMemoryUsers users = new InMemoryUsers();
    private final RecordingIdentityAdmin identity = new RecordingIdentityAdmin();

    private final ListUsersService service = new ListUsersService(users, identity);

    @Test
    void pageComesFromKeycloakAndMissingLocalProfileIsCreated() {
        User existing = users.insertIfAbsent(ADMIN_KEYCLOAK_ID, "admin@example.com", CREATED_AT);
        identity.page = new IdentityUserPage(
                List.of(
                        identityUser(ADMIN_KEYCLOAK_ID, "admin@example.com", "Админ", "Админов", Role.ADMIN, true),
                        identityUser(
                                CLIENT_KEYCLOAK_ID, "client@example.com", "Клиент", "Клиентов", Role.CLIENT, false)),
                2);

        AdminUserPage page = service.list("", 0, 20);

        assertThat(page.content())
                .extracting(user -> user.id(), user -> user.email(), user -> user.role(), user -> user.enabled())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(existing.id(), "admin@example.com", Role.ADMIN, true),
                        org.assertj.core.groups.Tuple.tuple(
                                users.findByKeycloakId(CLIENT_KEYCLOAK_ID)
                                        .orElseThrow()
                                        .id(),
                                "client@example.com",
                                Role.CLIENT,
                                false));
        assertThat(page.content().get(0).fullName()).isEqualTo("Админ Админов");
        assertThat(page.content().get(1).createdAt()).isEqualTo(CREATED_AT);
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalPages()).isEqualTo(1);
    }

    @Test
    void pageAndSizeAreClampedBeforeKeycloak() {
        identity.page = new IdentityUserPage(List.of(), 0);

        service.list(null, -3, 500);

        assertThat(identity.lastSearch).isEmpty();
        assertThat(identity.lastPage).isZero();
        assertThat(identity.lastSize).isEqualTo(100);
    }

    @Test
    void emptyKeycloakPageGivesEmptyPageWithZeroTotalPages() {
        identity.page = new IdentityUserPage(List.of(), 0);

        AdminUserPage page = service.list("нет такого", 2, 20);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
        assertThat(page.totalPages()).isZero();
        assertThat(identity.lastSearch).isEqualTo("нет такого");
    }

    private static IdentityUser identityUser(
            UUID id, String email, String firstName, String lastName, Role role, boolean enabled) {
        return new IdentityUser(id, email, email, firstName, lastName, enabled, role, CREATED_AT);
    }

    private static final class RecordingIdentityAdmin implements IdentityAdmin {

        private IdentityUserPage page = new IdentityUserPage(List.of(), 0);
        private String lastSearch;
        private int lastPage;
        private int lastSize;

        @Override
        public IdentityUserPage findUsers(String search, int page, int size) {
            this.lastSearch = search;
            this.lastPage = page;
            this.lastSize = size;
            return this.page;
        }

        @Override
        public Optional<IdentityUser> findById(UUID keycloakId) {
            return page.content().stream()
                    .filter(user -> user.id().equals(keycloakId))
                    .findFirst();
        }

        @Override
        public void setEnabled(UUID keycloakId, boolean enabled) {
            throw new UnsupportedOperationException();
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
            throw new UnsupportedOperationException();
        }
    }

    private static final class InMemoryUsers implements UserRepository {

        private final Map<UUID, User> byKeycloakId = new HashMap<>();
        private long sequence = 0;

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
