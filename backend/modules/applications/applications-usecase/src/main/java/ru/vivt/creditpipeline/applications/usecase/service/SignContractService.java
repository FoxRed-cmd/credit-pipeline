package ru.vivt.creditpipeline.applications.usecase.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.IdentityVerificationRequiredException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.error.OfferExpiredException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSignedEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.in.SignContractUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.applications.usecase.result.ContractView;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.identity.api.port.IdentityVerificationQuery;

/**
 * Подписание договора: срок одобрения не истёк и есть действующее подтверждение
 * личности. Без подтверждения возвращается {@code identity-verification-required},
 * сам {@code auth_time} здесь уже не проверяется — он проверялся на {@code start}.
 */
@Service
@Transactional
public class SignContractService implements SignContractUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final IdentityVerificationQuery identityVerifications;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public SignContractService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            IdentityVerificationQuery identityVerifications,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.applications = applications;
        this.history = history;
        this.identityVerifications = identityVerifications;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public ContractView sign(long applicationId) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireOwned(applicationId, account);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (application.status() == ApplicationStatus.APPROVED
                && (application.approvalExpiresAt() == null
                        || !application.approvalExpiresAt().isAfter(now))) {
            throw new OfferExpiredException();
        }
        if (application.status() != ApplicationStatus.APPROVED) {
            throw new InvalidStatusTransitionException("Подписать можно только одобренную заявку");
        }
        if (!identityVerifications.hasValidVerification(applicationId, now.toInstant())) {
            throw new IdentityVerificationRequiredException();
        }

        ApplicationStatus target = ApplicationTransitions.byUser(
                        application.status(),
                        ApplicationEvent.SIGN,
                        account.role().name())
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Переход sign из статуса %s недоступен".formatted(application.status())));
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(new StatusHistory(
                null,
                saved.id(),
                application.status(),
                target,
                ApplicationEvent.SIGN.code(),
                null,
                account.id(),
                account.email(),
                now));
        events.publishEvent(new ApplicationSignedEvent(saved.id()));
        audit.record(new AuditEntry(
                account.id(), AuditAction.SIGN, "CreditApplication", saved.id(), Map.of("status", target.name())));
        return contract(saved, now);
    }

    private static ContractView contract(CreditApplication application, OffsetDateTime signedAt) {
        OffsetDateTime createdAt = Objects.requireNonNullElse(application.decidedAt(), signedAt);
        return new ContractView(
                "ДК-%d-%06d".formatted(createdAt.getYear(), application.id()),
                Objects.requireNonNullElse(application.amount(), BigDecimal.ZERO),
                application.termMonths(),
                Objects.requireNonNullElse(application.currentRate(), BigDecimal.ZERO),
                Objects.requireNonNullElse(application.monthlyPayment(), BigDecimal.ZERO),
                createdAt.plusMonths(1).toLocalDate(),
                createdAt,
                signedAt);
    }
}
