package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationApprovedEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationDecisionMadeEvent;
import ru.vivt.creditpipeline.applications.api.event.DocumentsRequestedEvent;
import ru.vivt.creditpipeline.applications.api.model.ManualDecision;
import ru.vivt.creditpipeline.applications.api.port.OfficerReviewFlow;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.DecisionMode;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.in.RequestDocumentsUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.clients.api.port.ClientDocumentVerification;
import ru.vivt.creditpipeline.clients.api.port.ClientProfileLock;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

/**
 * Действия специалиста в очереди исключений (спека 01 §3.1): запрос документов, пересчёт
 * скоринга и ручное решение. Каждый сценарий проверяет переход и роль, пишет историю,
 * аудит и события; сами расчёт и решение выполняют соседние модули.
 */
@Service
@Transactional
public class OfficerReviewService implements RequestDocumentsUseCase, OfficerReviewFlow {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final ClientDirectory clients;
    private final ClientDocumentVerification clientDocuments;
    private final ClientProfileLock profileLocks;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public OfficerReviewService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            ClientDirectory clients,
            ClientDocumentVerification clientDocuments,
            ClientProfileLock profileLocks,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.clients = clients;
        this.clientDocuments = clientDocuments;
        this.profileLocks = profileLocks;
        this.applications = applications;
        this.history = history;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public CreditApplication requestDocuments(long applicationId, String comment, List<String> documentTypes) {
        CurrentUser officer = requireOfficer();
        CreditApplication application = access.requireVisible(applicationId, officer);
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = transition(application, ApplicationEvent.REQUEST_DOCUMENTS, officer, comment, now);
        events.publishEvent(new DocumentsRequestedEvent(
                saved.id(), clientUserId(saved), saved.number(), List.copyOf(documentTypes)));
        audit.record(ApplicationStatusAudit.byUser(
                officer,
                application,
                saved,
                ApplicationEvent.REQUEST_DOCUMENTS,
                comment,
                Map.of("documentTypes", documentTypes)));
        return saved;
    }

    @Override
    public void beginScoringRerun(long applicationId) {
        CurrentUser officer = requireOfficer();
        CreditApplication application = access.requireVisible(applicationId, officer);
        String comment = "Пересчёт скоринга специалистом";
        CreditApplication saved =
                transition(application, ApplicationEvent.RERUN_SCORING, officer, comment, OffsetDateTime.now(clock));
        audit.record(
                ApplicationStatusAudit.byUser(officer, application, saved, ApplicationEvent.RERUN_SCORING, comment));
    }

    @Override
    public void applyManualDecision(long applicationId, ManualDecision decision) {
        CreditApplication application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        ApplicationEvent event = decision.approved() ? ApplicationEvent.APPROVE : ApplicationEvent.REJECT;
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = transition(
                application,
                event,
                decision.decidedByUserId(),
                decision.decidedByEmail(),
                decision.reason(),
                now,
                DecisionMode.MANUAL);
        // Ручное решение — и одобрение, и отказ — означает, что человек посмотрел документы:
        // набор получает отметку проверки (ADR 0024), профиль — постоянный замок (ADR 0022).
        // Автоотказ сюда не попадает и не проверяет ничего.
        clientDocuments.markVerified(saved.clientId(), now);
        if (decision.approved()) {
            events.publishEvent(new ApplicationApprovedEvent(saved.id(), saved.clientId(), saved.number()));
            events.publishEvent(new ApplicationDecisionMadeEvent(
                    saved.id(), saved.clientId(), saved.number(), true, false, decision.reason()));
        } else {
            events.publishEvent(new ApplicationDecisionMadeEvent(
                    saved.id(), saved.clientId(), saved.number(), false, false, decision.reason()));
        }
        lockProfile(saved, decision);
    }

    private void lockProfile(CreditApplication application, ManualDecision decision) {
        if (!profileLocks.lockProfile(application.clientId(), OffsetDateTime.now(clock))) {
            return;
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("actor", decision.decidedByEmail());
        details.put("applicationNumber", application.number());
        details.put("decision", decision.approved() ? "APPROVED" : "REJECTED");
        audit.record(new AuditEntry(
                decision.decidedByUserId(),
                AuditAction.PROFILE_LOCKED,
                "ClientProfile",
                application.clientId(),
                details));
    }

    private CreditApplication transition(
            CreditApplication application,
            ApplicationEvent event,
            CurrentUser officer,
            String comment,
            OffsetDateTime now) {
        return transition(application, event, officer.id(), officer.email(), comment, now, null);
    }

    private CreditApplication transition(
            CreditApplication application,
            ApplicationEvent event,
            long changedByUserId,
            String changedByEmail,
            String comment,
            OffsetDateTime now) {
        return transition(application, event, changedByUserId, changedByEmail, comment, now, null);
    }

    private CreditApplication transition(
            CreditApplication application,
            ApplicationEvent event,
            long changedByUserId,
            String changedByEmail,
            String comment,
            OffsetDateTime now,
            DecisionMode decisionMode) {
        ApplicationStatus target = ApplicationTransitions.byUser(application.status(), event, Role.OFFICER.name())
                .orElseThrow(
                        () -> new InvalidStatusTransitionException("Переход %s из статуса %s недоступен специалисту"
                                .formatted(event.code(), application.status())));
        CreditApplication updated = application.withStatus(target, now);
        if (decisionMode != null) {
            updated = updated.withDecisionMode(decisionMode, now);
        }
        CreditApplication saved = applications.save(updated);
        history.append(new StatusHistory(
                null,
                saved.id(),
                application.status(),
                target,
                event.code(),
                comment,
                changedByUserId,
                changedByEmail,
                now));
        ApplicationStatusEvents.publish(events, saved, now);
        return saved;
    }

    private CurrentUser requireOfficer() {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        if (account.role() != Role.OFFICER) {
            throw new ForbiddenOperationException("Действие доступно только кредитному специалисту");
        }
        return account;
    }

    private long clientUserId(CreditApplication application) {
        return clients.findById(application.clientId())
                .map(ClientProfile::userId)
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет клиента %d".formatted(application.id(), application.clientId())));
    }
}
