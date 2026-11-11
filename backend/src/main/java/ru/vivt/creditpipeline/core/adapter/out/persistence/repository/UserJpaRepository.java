package ru.vivt.creditpipeline.core.adapter.out.persistence.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.UserEntity;

public interface UserJpaRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByKeycloakId(UUID keycloakId);

    Optional<UserEntity> findByEmail(String email);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
                    INSERT INTO users (keycloak_id, email, created_at)
                    VALUES (:keycloakId, :email, :createdAt)
                    ON CONFLICT (keycloak_id) DO NOTHING
                    """, nativeQuery = true)
    void insertIfAbsent(
            @Param("keycloakId") UUID keycloakId,
            @Param("email") String email,
            @Param("createdAt") OffsetDateTime createdAt);
}
