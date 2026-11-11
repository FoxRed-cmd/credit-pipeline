package ru.vivt.creditpipeline.accounts.usecase.port.out;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.vivt.creditpipeline.accounts.domain.model.User;

/** Исходящий порт хранения учётных записей. */
public interface UserRepository {

    Optional<User> findByKeycloakId(UUID keycloakId);

    Optional<User> findByEmail(String email);

    Optional<User> findById(Long id);

    List<User> findAllByIds(Collection<Long> ids);

    User insertIfAbsent(UUID keycloakId, String email, OffsetDateTime createdAt);

    void updateEmail(Long id, String email);
}
