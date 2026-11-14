package ru.vivt.creditpipeline.identity.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.identity.api.error.OtpInvalidException;
import ru.vivt.creditpipeline.identity.api.error.OtpRateLimitedException;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationResult;
import ru.vivt.creditpipeline.identity.api.port.ConfirmIdentityVerification;
import ru.vivt.creditpipeline.identity.domain.model.IdentityChannel;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerification;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerificationStatus;
import ru.vivt.creditpipeline.identity.domain.service.IdentityCodeHasher;
import ru.vivt.creditpipeline.identity.domain.service.PhoneMasker;
import ru.vivt.creditpipeline.identity.usecase.port.out.IdentityVerificationRepository;

/**
 * Проверка одноразового кода: HMAC, пять попыток, код живёт 5 минут. Успех создаёт
 * подтверждение на 15 минут и делает код одноразовым, ошибка расходует попытку и
 * попадает в аудит.
 */
@Service
@Transactional(noRollbackFor = {OtpInvalidException.class, OtpRateLimitedException.class})
public class ConfirmIdentityVerificationService implements ConfirmIdentityVerification {

    private final IdentityApplicationAccess access;
    private final IdentityVerificationRepository verifications;
    private final IdentityCodeHasher hasher;
    private final AuditRecorder audit;
    private final Clock clock;

    public ConfirmIdentityVerificationService(
            IdentityApplicationAccess access,
            IdentityVerificationRepository verifications,
            IdentityCodeHasher hasher,
            AuditRecorder audit,
            Clock clock) {
        this.access = access;
        this.verifications = verifications;
        this.hasher = hasher;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public IdentityVerificationResult confirm(long applicationId, String code, String ip) {
        IdentityApplicationAccess.OwnedApplication owned = access.requireOwned(applicationId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        IdentityVerification challenge = verifications
                .findLatestForUpdate(applicationId)
                .orElseGet(() -> {
                    recordFailed(owned, ip, 0, "no-code");
                    throw new OtpInvalidException(0);
                });

        if (challenge.status() == IdentityVerificationStatus.FAILED) {
            throw new OtpRateLimitedException();
        }
        if (challenge.status() == IdentityVerificationStatus.CONFIRMED) {
            recordFailed(owned, ip, 0, "already-used");
            throw new OtpInvalidException(0);
        }
        if (challenge.status() == IdentityVerificationStatus.EXPIRED) {
            recordFailed(owned, ip, 0, "code-expired");
            throw new OtpInvalidException(0);
        }
        if (!challenge.isCodeAlive(now)) {
            verifications.save(challenge.expire());
            recordFailed(owned, ip, 0, "code-expired");
            throw new OtpInvalidException(0);
        }
        if (!challenge.hasAttemptsLeft()) {
            verifications.save(challenge.recordFailedAttempt());
            recordFailed(owned, ip, 0, "attempts-exhausted");
            throw new OtpRateLimitedException();
        }

        String entered = code == null ? "" : code;
        boolean valid = entered.matches("\\d{6}") && hasher.matches(entered, challenge.salt(), challenge.codeHash());
        if (!valid) {
            IdentityVerification failed = verifications.save(challenge.recordFailedAttempt());
            recordFailed(owned, ip, failed.attemptsLeft(), "wrong-code");
            throw new OtpInvalidException(failed.attemptsLeft());
        }

        IdentityVerification confirmed = verifications.save(challenge.confirm(now));
        recordConfirmed(owned, ip);
        return new IdentityVerificationResult(
                confirmed.confirmedAt(),
                confirmed.validUntil(),
                IdentityChannel.SMS.name(),
                PhoneMasker.mask(owned.client().phone()));
    }

    private void recordFailed(
            IdentityApplicationAccess.OwnedApplication owned, String ip, int attemptsLeft, String reason) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("channel", IdentityChannel.SMS.name());
        details.put("attemptsLeft", attemptsLeft);
        details.put("reason", reason);
        if (ip != null) {
            details.put("ip", ip);
        }
        audit.record(new AuditEntry(
                owned.user().id(),
                AuditAction.IDENTITY_FAILED,
                "CreditApplication",
                owned.application().applicationId(),
                details));
    }

    private void recordConfirmed(IdentityApplicationAccess.OwnedApplication owned, String ip) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("channel", IdentityChannel.SMS.name());
        if (ip != null) {
            details.put("ip", ip);
        }
        audit.record(new AuditEntry(
                owned.user().id(),
                AuditAction.IDENTITY_CONFIRMED,
                "CreditApplication",
                owned.application().applicationId(),
                details));
    }
}
