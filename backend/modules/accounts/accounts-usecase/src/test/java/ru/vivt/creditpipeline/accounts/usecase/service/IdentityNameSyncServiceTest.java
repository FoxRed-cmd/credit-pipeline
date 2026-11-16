package ru.vivt.creditpipeline.accounts.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.accounts.api.error.KeycloakUnavailableException;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;

/** Синхронизация имени: канонично имя профиля, сбой Keycloak не пробрасывается. */
class IdentityNameSyncServiceTest {

    private static final UUID KEYCLOAK_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");

    private final RecordingIdentityAdmin identities = new RecordingIdentityAdmin();
    private final IdentityNameSyncService sync = new IdentityNameSyncService(identities);

    @Test
    void sendsTrimmedProfileNameToKeycloak() {
        sync.sync(KEYCLOAK_ID, " Иван ", " Иванов ");

        assertThat(identities.updated).containsExactly(new Update(KEYCLOAK_ID, "Иван", "Иванов"));
    }

    @Test
    void keycloakFailureIsLoggedAndSwallowed() {
        identities.failure = new KeycloakUnavailableException("Admin API Keycloak недоступен", null);

        assertThatCode(() -> sync.sync(KEYCLOAK_ID, "Иван", "Иванов")).doesNotThrowAnyException();
        assertThat(identities.updated).isEmpty();
    }

    @Test
    void blankNameIsNotSentToKeycloak() {
        sync.sync(KEYCLOAK_ID, " ", "Иванов");
        sync.sync(null, "Иван", "Иванов");

        assertThat(identities.updated).isEmpty();
    }

    private record Update(UUID keycloakId, String firstName, String lastName) {}

    private static final class RecordingIdentityAdmin implements IdentityAdmin {

        private final List<Update> updated = new ArrayList<>();
        private RuntimeException failure;

        @Override
        public IdentityUserPage findUsers(String search, int page, int size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<IdentityUser> findById(UUID keycloakId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setEnabled(UUID keycloakId, boolean enabled) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void updateNames(UUID keycloakId, String firstName, String lastName) {
            if (failure != null) {
                throw failure;
            }
            updated.add(new Update(keycloakId, firstName, lastName));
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
}
