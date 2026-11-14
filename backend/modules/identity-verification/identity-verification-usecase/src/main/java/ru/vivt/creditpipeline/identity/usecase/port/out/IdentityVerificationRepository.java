package ru.vivt.creditpipeline.identity.usecase.port.out;

import java.time.OffsetDateTime;
import java.util.Optional;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerification;

/** Хранение попыток подтверждения личности; строки не удаляются. */
public interface IdentityVerificationRepository {

    IdentityVerification save(IdentityVerification verification);

    /** Последняя попытка с блокировкой строки: параллельный confirm не спишет попытку дважды. */
    Optional<IdentityVerification> findLatestForUpdate(long applicationId);

    /** Последнее успешное подтверждение по заявке, даже если 15 минут уже истекли. */
    Optional<IdentityVerification> findLastConfirmed(long applicationId);

    Optional<OffsetDateTime> findLatestSentAt(long clientId);

    int countSentSince(long clientId, OffsetDateTime since);

    /** Прежние незакрытые коды заявки больше не действуют после новой отправки. */
    int expirePending(long applicationId);
}
