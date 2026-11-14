package ru.vivt.creditpipeline.identity.usecase.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.error.OfferExpiredException;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.identity.api.error.OtpRateLimitedException;
import ru.vivt.creditpipeline.identity.api.error.ReauthenticationRequiredException;
import ru.vivt.creditpipeline.identity.api.model.IdentityApplicationState;
import ru.vivt.creditpipeline.identity.api.model.IdentityChallenge;
import ru.vivt.creditpipeline.identity.api.port.StartIdentityVerification;
import ru.vivt.creditpipeline.identity.domain.model.IdentityChannel;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerification;
import ru.vivt.creditpipeline.identity.domain.model.IdentityVerificationPolicy;
import ru.vivt.creditpipeline.identity.domain.service.IdentityCodeHasher;
import ru.vivt.creditpipeline.identity.domain.service.PhoneMasker;
import ru.vivt.creditpipeline.identity.usecase.port.out.IdentityVerificationRepository;
import ru.vivt.creditpipeline.identity.usecase.port.out.SmsGateway;

/**
 * Запуск подтверждения личности: только владелец одобренной заявки, свежий вход в
 * Keycloak, не больше одной отправки в 60 секунд и пяти за 15 минут. Прежние коды
 * заявки закрываются, новый код уходит в SMS-шлюз.
 */
@Service
@Transactional
public class StartIdentityVerificationService implements StartIdentityVerification {

    private final IdentityApplicationAccess access;
    private final IdentityVerificationRepository verifications;
    private final SmsGateway smsGateway;
    private final IdentityCodeHasher hasher;
    private final AuditRecorder audit;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public StartIdentityVerificationService(
            IdentityApplicationAccess access,
            IdentityVerificationRepository verifications,
            SmsGateway smsGateway,
            IdentityCodeHasher hasher,
            AuditRecorder audit,
            Clock clock) {
        this.access = access;
        this.verifications = verifications;
        this.smsGateway = smsGateway;
        this.hasher = hasher;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public IdentityChallenge start(long applicationId, String ip) {
        IdentityApplicationAccess.OwnedApplication owned = access.requireOwned(applicationId);
        Instant now = Instant.now(clock);
        OffsetDateTime timestamp = OffsetDateTime.ofInstant(now, clock.getZone());

        requireFreshAuthentication(owned, now);
        IdentityApplicationState application = owned.application();
        if (!application.approved()) {
            throw new InvalidStatusTransitionException("Подтверждение личности доступно только для одобренной заявки");
        }
        if (application.offerExpired(timestamp)) {
            throw new OfferExpiredException();
        }

        long clientId = owned.client().id();
        requireSendLimits(clientId, timestamp);

        verifications.expirePending(applicationId);

        String code = "%06d".formatted(random.nextInt(1_000_000));
        byte[] saltBytes = new byte[16];
        random.nextBytes(saltBytes);
        String salt = HexFormat.of().formatHex(saltBytes);
        IdentityVerification challenge = IdentityVerification.pending(
                clientId,
                applicationId,
                IdentityChannel.SMS,
                hasher.hash(code, salt),
                salt,
                timestamp,
                timestamp.plus(IdentityVerificationPolicy.CODE_TTL),
                ip);
        IdentityVerification saved = verifications.save(challenge);

        SmsGateway.SmsDispatch dispatch = smsGateway.send(owned.client().phone(), code);
        recordCodeSent(owned, ip);
        return new IdentityChallenge(
                saved.id(),
                PhoneMasker.mask(owned.client().phone()),
                saved.expiresAt(),
                saved.sentAt().plus(IdentityVerificationPolicy.RESEND_INTERVAL),
                saved.attemptsLeft(),
                dispatch.debugCode().orElse(null));
    }

    private void requireFreshAuthentication(IdentityApplicationAccess.OwnedApplication owned, Instant now) {
        Instant authenticatedAt = owned.user().authenticatedAt();
        if (authenticatedAt == null
                || authenticatedAt
                        .plus(IdentityVerificationPolicy.AUTH_TIME_MAX_AGE)
                        .isBefore(now)) {
            throw new ReauthenticationRequiredException();
        }
    }

    private void requireSendLimits(long clientId, OffsetDateTime now) {
        OffsetDateTime windowStart = now.minus(IdentityVerificationPolicy.SEND_WINDOW);
        boolean tooSoon = verifications
                .findLatestSentAt(clientId)
                .map(sentAt ->
                        sentAt.plus(IdentityVerificationPolicy.RESEND_INTERVAL).isAfter(now))
                .orElse(false);
        if (tooSoon || verifications.countSentSince(clientId, windowStart) >= IdentityVerificationPolicy.MAX_SENDS) {
            throw new OtpRateLimitedException();
        }
    }

    private void recordCodeSent(IdentityApplicationAccess.OwnedApplication owned, String ip) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("channel", IdentityChannel.SMS.name());
        details.put("phoneMasked", PhoneMasker.mask(owned.client().phone()));
        if (ip != null) {
            details.put("ip", ip);
        }
        audit.record(new AuditEntry(
                owned.user().id(),
                AuditAction.IDENTITY_CODE_SENT,
                "CreditApplication",
                owned.application().applicationId(),
                details));
    }
}
