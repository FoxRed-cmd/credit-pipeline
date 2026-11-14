package ru.vivt.creditpipeline.identity.usecase.service;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationSummary;
import ru.vivt.creditpipeline.identity.api.port.IdentityVerificationQuery;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerification;
import ru.vivt.creditpipeline.identity.domain.service.PhoneMasker;
import ru.vivt.creditpipeline.identity.usecase.port.out.IdentityVerificationRepository;

/** Read-модель подтверждения для карточки заявки и предусловия подписания. */
@Service
@Transactional(readOnly = true)
public class IdentityVerificationQueryService implements IdentityVerificationQuery {

    private final IdentityVerificationRepository verifications;
    private final ClientDirectory clients;
    private final Clock clock;

    public IdentityVerificationQueryService(
            IdentityVerificationRepository verifications, ClientDirectory clients, Clock clock) {
        this.verifications = verifications;
        this.clients = clients;
        this.clock = clock;
    }

    @Override
    public boolean hasValidVerification(long applicationId, Instant now) {
        OffsetDateTime timestamp = OffsetDateTime.ofInstant(now, clock.getZone());
        return verifications
                .findLastConfirmed(applicationId)
                .filter(verification -> verification.isConfirmedAndValid(timestamp))
                .isPresent();
    }

    @Override
    public Optional<IdentityVerificationSummary> findLastConfirmed(long applicationId) {
        return verifications.findLastConfirmed(applicationId).map(this::summary);
    }

    private IdentityVerificationSummary summary(IdentityVerification verification) {
        String phoneMasked = clients.findById(verification.clientId())
                .map(ClientProfile::phone)
                .map(PhoneMasker::mask)
                .orElse("***");
        return new IdentityVerificationSummary(
                verification.confirmedAt(),
                verification.validUntil(),
                verification.channel().name(),
                phoneMasked);
    }
}
