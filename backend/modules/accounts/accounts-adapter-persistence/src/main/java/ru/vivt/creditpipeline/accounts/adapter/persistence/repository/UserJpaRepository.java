package ru.vivt.creditpipeline.accounts.adapter.persistence.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.accounts.adapter.persistence.entity.UserEntity;

public interface UserJpaRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByKeycloakId(UUID keycloakId);

    Optional<UserEntity> findByEmail(String email);

    /**
     * Ленивое создание строки при первом запросе. Конфликт ловится по любому уникальному
     * ключу, а не только по {@code keycloak_id}: параллельные первые запросы (сайдбар,
     * страница, редирект после входа) вставляют ту же строку с тем же адресом, и второй
     * INSERT иначе падал бы на {@code users_email_key}.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
                    INSERT INTO accounts.users (keycloak_id, email, created_at)
                    VALUES (:keycloakId, :email, :createdAt)
                    ON CONFLICT DO NOTHING
                    """, nativeQuery = true)
    void insertIfAbsent(
            @Param("keycloakId") UUID keycloakId,
            @Param("email") String email,
            @Param("createdAt") OffsetDateTime createdAt);

    /**
     * Адрес меняется одним UPDATE: уникальный индекс срабатывает сразу, поэтому гонку за
     * адрес при подтверждении смены почты видно как конфликт, а не как ошибку коммита.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserEntity user set user.email = :email where user.id = :id")
    int updateEmail(@Param("id") Long id, @Param("email") String email);
}
