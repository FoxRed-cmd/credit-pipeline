package ru.vivt.creditpipeline.identity.api.port;

import java.time.Instant;
import java.util.Optional;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationSummary;

/**
 * Что соседние модули знают о подтверждении личности. Реализуется модулем
 * {@code identity-verification}; заявки не видят его домен и хранение.
 */
public interface IdentityVerificationQuery {

    /** Действующее подтверждение на момент {@code now}; {@code false}, если его нет или срок истёк. */
    boolean hasValidVerification(long applicationId, Instant now);

    /** Последнее успешное подтверждение по заявке, даже если срок уже истёк. */
    Optional<IdentityVerificationSummary> findLastConfirmed(long applicationId);
}
