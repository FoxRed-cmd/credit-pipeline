package ru.vivt.creditpipeline.accounts.adapter.persistence.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.accounts.adapter.persistence.entity.PendingEmailChangeEntity;

public interface PendingEmailChangeJpaRepository extends JpaRepository<PendingEmailChangeEntity, Long> {

    Optional<PendingEmailChangeEntity> findByTokenHash(String tokenHash);

    Optional<PendingEmailChangeEntity> findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(Long userId);

    long deleteByUserIdAndUsedAtIsNull(Long userId);

    /** {@code null}, если смену ещё ни разу не подтверждали. */
    @Query("select max(change.usedAt) from PendingEmailChangeEntity change where change.userId = :userId")
    OffsetDateTime findLatestUsedAt(@Param("userId") Long userId);
}
