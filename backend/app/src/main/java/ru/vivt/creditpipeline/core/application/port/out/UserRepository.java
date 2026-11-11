package ru.vivt.creditpipeline.core.application.port.out;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import ru.vivt.creditpipeline.core.domain.model.User;

/** Исходящий порт хранения учётных записей. */
public interface UserRepository {

    Optional<User> findByKeycloakId(UUID keycloakId);

    Optional<User> findByEmail(String email);

    Optional<User> findById(Long id);

    User insertIfAbsent(UUID keycloakId, String email, OffsetDateTime createdAt);

    void updateEmail(Long id, String email);
}
