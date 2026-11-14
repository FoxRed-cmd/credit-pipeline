package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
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
import ru.vivt.creditpipeline.applications.usecase.port.in.ResolveApproval;
import ru.vivt.creditpipeline.applications.usecase.port.in.SignContractUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.api.port.ContractSigning;
import ru.vivt.creditpipeline.identity.api.port.IdentityVerificationQuery;

/**
 * Подписание договора: срок одобрения не истёк и есть действующее подтверждение
 * личности. Без подтверждения возвращается {@code identity-verification-required},
 * сам {@code auth_time} здесь уже не проверяется — он проверялся на {@code start}.
 *
 * <p>Если срок истёк, заявка переводится в {@code EXPIRED}, а клиент получает
 * {@code offer-expired}; поэтому исключение не откатывает транзакцию перехода.
 */
@Service
@Transactional(noRollbackFor = OfferExpiredException.class)
public class SignContractService implements SignContractUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final IdentityVerificationQuery identityVerifications;
    private final ContractSigning contracts;
    private final ResolveApproval offers;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public SignContractService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            IdentityVerificationQuery identityVerifications,
            ContractSigning contracts,
            ResolveApproval offers,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.applications = applications;
        this.history = history;
        this.identityVerifications = identityVerifications;
        this.contracts = contracts;
        this.offers = offers;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public ContractSummary sign(long applicationId) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireOwned(applicationId, account);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (application.status() == ApplicationStatus.APPROVED && application.approvalExpired(now)) {
            offers.resolve(applicationId);
            throw new OfferExpiredException();
        }
        if (application.status() != ApplicationStatus.APPROVED) {
            throw new InvalidStatusTransitionException("Подписать можно только одобренную заявку");
        }
        if (!identityVerifications.hasValidVerification(applicationId, now.toInstant())) {
            throw new IdentityVerificationRequiredException();
        }
        // Договор фиксируется до смены статуса: при расхождении данных заявка не останется
        // подписанной без договора.
        ContractSummary contract = contracts.markSigned(applicationId, now);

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
        ApplicationStatusEvents.publish(events, saved, now);
        audit.record(new AuditEntry(
                account.id(), AuditAction.SIGN, "CreditApplication", saved.id(), Map.of("status", target.name())));
        return contract;
    }
}
