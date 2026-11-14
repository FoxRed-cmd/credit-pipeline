package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationIssuedManuallyEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.in.IssueApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;

/**
 * Аварийная выдача: специалист или администратор выдают кредит, если автоматическая
 * выдача после подписи не прошла. Штатный путь — активность воркфлоу {@code issue}.
 */
@Service
@Transactional
public class IssueApplicationService implements IssueApplicationUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public IssueApplicationService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.applications = applications;
        this.history = history;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public CreditApplication issue(long applicationId) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireVisible(applicationId, account);
        OffsetDateTime now = OffsetDateTime.now(clock);
        ApplicationStatus target = ApplicationTransitions.byUser(
                        application.status(),
                        ApplicationEvent.ISSUE_MANUALLY,
                        account.role().name())
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Аварийная выдача из статуса %s недоступна".formatted(application.status())));
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(new StatusHistory(
                null,
                saved.id(),
                application.status(),
                target,
                ApplicationEvent.ISSUE_MANUALLY.code(),
                "Аварийная выдача",
                account.id(),
                account.email(),
                now));
        events.publishEvent(new ApplicationIssuedManuallyEvent(saved.id()));
        ApplicationStatusEvents.publish(events, saved, now);
        audit.record(new AuditEntry(
                account.id(),
                AuditAction.ISSUE,
                "CreditApplication",
                saved.id(),
                Map.of("status", target.name(), "mode", ApplicationEvent.ISSUE_MANUALLY.code())));
        return saved;
    }
}
