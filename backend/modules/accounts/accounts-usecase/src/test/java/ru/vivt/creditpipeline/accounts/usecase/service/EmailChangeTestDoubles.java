package ru.vivt.creditpipeline.accounts.usecase.service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.port.out.PendingEmailChangeRepository;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;

/**
 * Подделки для сценариев смены почты: ожидания, зеркало пользователей и Admin API Keycloak.
 * Каждая подделка повторяет контракт порта, а не внутреннее устройство адаптера.
 */
final class EmailChangeTestDoubles {

    private EmailChangeTestDoubles() {}

    static final class InMemoryPendingChanges implements PendingEmailChangeRepository {

        private final Map<Long, PendingEmailChange> saved = new LinkedHashMap<>();
        private final List<Long> deletedForUser = new ArrayList<>();
        private long nextId = 1;

        List<PendingEmailChange> all() {
            return new ArrayList<>(saved.values());
        }

        Optional<PendingEmailChange> last() {
            return saved.values().stream().reduce((first, second) -> second);
        }

        List<Long> deletedForUser() {
            return deletedForUser;
        }

        @Override
        public PendingEmailChange save(PendingEmailChange change) {
            long id = nextId++;
            PendingEmailChange persisted = new PendingEmailChange(
                    id,
                    change.userId(),
                    change.newEmail(),
                    change.tokenHash(),
                    change.expiresAt(),
                    change.usedAt(),
                    change.createdAt());
            saved.put(id, persisted);
            return persisted;
        }

        @Override
        public Optional<PendingEmailChange> findByTokenHash(String tokenHash) {
            return saved.values().stream()
                    .filter(change -> change.tokenHash().equals(tokenHash))
                    .findFirst();
        }

        @Override
        public Optional<PendingEmailChange> findActiveByUserId(long userId) {
            return saved.values().stream()
                    .filter(change -> change.userId() == userId && !change.isUsed())
                    .reduce((first, second) -> second);
        }

        @Override
        public void markActiveUsedByUserId(long userId, OffsetDateTime usedAt) {
            saved.replaceAll((id, change) -> change.userId() == userId && !change.isUsed()
                    ? new PendingEmailChange(
                            change.id(),
                            change.userId(),
                            change.newEmail(),
                            change.tokenHash(),
                            change.expiresAt(),
                            usedAt,
                            change.createdAt())
                    : change);
        }

        @Override
        public void deleteActiveByUserId(long userId) {
            deletedForUser.add(userId);
            saved.values().removeIf(change -> change.userId() == userId && !change.isUsed());
        }

        @Override
        public OffsetDateTime findLatestUsedAt(long userId) {
            return saved.values().stream()
                    .filter(change -> change.userId() == userId && change.isUsed())
                    .map(PendingEmailChange::usedAt)
                    .max(OffsetDateTime::compareTo)
                    .orElse(null);
        }

        @Override
        public void markUsed(long id, OffsetDateTime usedAt) {
            PendingEmailChange change = saved.get(id);
            saved.put(
                    id,
                    new PendingEmailChange(
                            change.id(),
                            change.userId(),
                            change.newEmail(),
                            change.tokenHash(),
                            change.expiresAt(),
                            usedAt,
                            change.createdAt()));
        }
    }

    static final class InMemoryUsers implements UserRepository {

        private final Map<Long, User> saved = new LinkedHashMap<>();
        private final List<String> updatedEmails = new ArrayList<>();

        void add(long id, UUID keycloakId, String email) {
            saved.put(id, new User(id, keycloakId, email, OffsetDateTime.parse("2026-01-05T09:00:00Z")));
        }

        User byId(long id) {
            return saved.get(id);
        }

        List<String> updatedEmails() {
            return updatedEmails;
        }

        @Override
        public Optional<User> findByKeycloakId(UUID keycloakId) {
            return saved.values().stream()
                    .filter(user -> user.keycloakId().equals(keycloakId))
                    .findFirst();
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return saved.values().stream()
                    .filter(user -> user.email().equals(email))
                    .findFirst();
        }

        @Override
        public Optional<User> findById(Long id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<User> findAllByIds(Collection<Long> ids) {
            return saved.values().stream()
                    .filter(user -> ids.contains(user.id()))
                    .toList();
        }

        @Override
        public User insertIfAbsent(UUID keycloakId, String email, OffsetDateTime createdAt) {
            return findByKeycloakId(keycloakId).orElseGet(() -> {
                long id = saved.size() + 1L;
                User created = new User(id, keycloakId, email, createdAt);
                saved.put(id, created);
                return created;
            });
        }

        @Override
        public void updateEmail(Long id, String email) {
            updatedEmails.add(email);
            User user = saved.get(id);
            saved.put(id, new User(user.id(), user.keycloakId(), email, user.createdAt()));
        }
    }

    static final class StubIdentityAdmin implements IdentityAdmin {

        private final List<String> emailsTaken = new ArrayList<>();
        private final Map<UUID, String> changedEmails = new LinkedHashMap<>();
        private boolean failOnChange;

        void take(String email) {
            emailsTaken.add(email);
        }

        void failOnChange() {
            failOnChange = true;
        }

        Map<UUID, String> changedEmails() {
            return changedEmails;
        }

        @Override
        public IdentityUserPage findUsers(String search, int page, int size) {
            return new IdentityUserPage(List.of(), 0);
        }

        @Override
        public Optional<IdentityUser> findById(UUID keycloakId) {
            return Optional.empty();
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
            if (failOnChange) {
                throw new IllegalStateException("Keycloak недоступен");
            }
            changedEmails.put(keycloakId, newEmail);
        }

        @Override
        public boolean emailTaken(String email) {
            return emailsTaken.contains(email);
        }

        @Override
        public void assignRole(UUID keycloakId, Role role) {
            throw new UnsupportedOperationException();
        }
    }
}
