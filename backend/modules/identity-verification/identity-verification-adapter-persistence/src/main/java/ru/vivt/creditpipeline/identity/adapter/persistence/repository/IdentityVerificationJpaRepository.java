package ru.vivt.creditpipeline.identity.adapter.persistence.repository;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.vivt.creditpipeline.identity.adapter.persistence.entity.IdentityVerificationEntity;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerificationStatus;

public interface IdentityVerificationJpaRepository extends JpaRepository<IdentityVerificationEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<IdentityVerificationEntity> findFirstByApplicationIdOrderBySentAtDescIdDesc(long applicationId);

    Optional<IdentityVerificationEntity> findFirstByApplicationIdAndStatusOrderByConfirmedAtDescIdDesc(
            long applicationId, IdentityVerificationStatus status);

    Optional<IdentityVerificationEntity> findFirstByClientIdOrderBySentAtDescIdDesc(long clientId);

    int countByClientIdAndSentAtGreaterThanEqual(long clientId, OffsetDateTime since);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update IdentityVerificationEntity verification
               set verification.status = :expired
             where verification.applicationId = :applicationId
               and verification.status = :pending
            """)
    int expirePending(
            @Param("applicationId") long applicationId,
            @Param("pending") IdentityVerificationStatus pending,
            @Param("expired") IdentityVerificationStatus expired);
}
