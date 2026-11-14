package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.error.OfferExpiredException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationDeclinedEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.in.DeclineContractUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.in.ResolveApproval;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;

/**
 * Отказ клиента от предложения. Подтверждение личности не требуется: отказ снижает риск,
 * а не создаёт обязательство. Просроченное одобрение сначала закрывается как
 * {@code EXPIRED}, клиент получает {@code offer-expired}.
 */
@Service
@Transactional(noRollbackFor = OfferExpiredException.class)
public class DeclineContractService implements DeclineContractUseCase {

    private static final int MAX_REASON_LENGTH = 500;

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ResolveApproval offers;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public DeclineContractService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ResolveApproval offers,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.applications = applications;
        this.history = history;
        this.offers = offers;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public CreditApplication decline(long applicationId, String reason) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireOwned(applicationId, account);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (reason != null && reason.length() > MAX_REASON_LENGTH) {
            throw new FieldValidationException(
                    Map.of("reason", "Причина отказа не должна быть длиннее %d символов".formatted(MAX_REASON_LENGTH)));
        }
        if (application.status() == ApplicationStatus.APPROVED && application.approvalExpired(now)) {
            offers.resolve(applicationId);
            throw new OfferExpiredException();
        }
        if (application.status() != ApplicationStatus.APPROVED) {
            throw new InvalidStatusTransitionException("Отказаться можно только от одобренной заявки");
        }

        ApplicationStatus target = ApplicationTransitions.byUser(
                        application.status(),
                        ApplicationEvent.DECLINE,
                        account.role().name())
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Переход decline из статуса %s недоступен".formatted(application.status())));
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(new StatusHistory(
                null,
                saved.id(),
                application.status(),
                target,
                ApplicationEvent.DECLINE.code(),
                reason,
                account.id(),
                account.email(),
                now));
        events.publishEvent(new ApplicationDeclinedEvent(saved.id()));
        ApplicationStatusEvents.publish(events, saved, now);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("status", target.name());
        if (reason != null && !reason.isBlank()) {
            details.put("reason", reason);
        }
        audit.record(new AuditEntry(account.id(), AuditAction.DECLINE, "CreditApplication", saved.id(), details));
        return saved;
    }
}
