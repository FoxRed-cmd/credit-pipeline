package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.model.ApprovalState;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.in.ResolveApproval;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;

/**
 * Разрешает одобренное предложение по текущему статусу заявки: подписанная заявка
 * выдаётся, просроченная — закрывается, остальные состояния возвращаются как есть.
 * Активность воркфлоу вызывает метод после сигнала или таймера, поэтому повторный вызов
 * обязан быть безопасным.
 */
@Service
@Transactional
public class ApprovalResolutionService implements ResolveApproval {

    private static final String OFFER_EXPIRED_REASON = "Срок действия одобрения истёк";

    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final AuditRecorder audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ApprovalResolutionService(
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            AuditRecorder audit,
            ApplicationEventPublisher events,
            Clock clock) {
        this.applications = applications;
        this.history = history;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OffsetDateTime approvalDeadline(long applicationId) {
        CreditApplication application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        return application.status() == ApplicationStatus.APPROVED ? application.approvalExpiresAt() : null;
    }

    @Override
    public ApprovalState resolve(long applicationId) {
        CreditApplication application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        return switch (application.status()) {
            case APPROVED -> resolveApproved(application);
            case CONTRACT_SIGNED -> issue(application);
            case ISSUED -> ApprovalState.ISSUED;
            case CANCELLED -> ApprovalState.CANCELLED;
            case EXPIRED -> ApprovalState.EXPIRED;
            default ->
                throw new IllegalStateException(
                        "Одобренное предложение не ожидается в статусе %s".formatted(application.status()));
        };
    }

    private ApprovalState resolveApproved(CreditApplication application) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (application.approvalExpired(now)) {
            expire(application, now);
            return ApprovalState.EXPIRED;
        }
        return ApprovalState.AWAITING_DECISION;
    }

    private ApprovalState issue(CreditApplication application) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = transition(application, ApplicationEvent.ISSUE, null, now);
        audit.record(new AuditEntry(
                null,
                AuditAction.ISSUE,
                "CreditApplication",
                saved.id(),
                java.util.Map.of("status", saved.status().name(), "actor", "система")));
        return ApprovalState.ISSUED;
    }

    private void expire(CreditApplication application, OffsetDateTime now) {
        CreditApplication saved = transition(application, ApplicationEvent.EXPIRE_OFFER, OFFER_EXPIRED_REASON, now);
        audit.record(new AuditEntry(
                null,
                AuditAction.EXPIRE,
                "CreditApplication",
                saved.id(),
                java.util.Map.of("status", saved.status().name(), "actor", "система")));
    }

    private CreditApplication transition(
            CreditApplication application, ApplicationEvent event, String reason, OffsetDateTime now) {
        ApplicationStatus target = ApplicationTransitions.bySystem(application.status(), event)
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Системный переход %s из статуса %s недоступен".formatted(event.code(), application.status())));
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(new StatusHistory(
                null, saved.id(), application.status(), target, event.code(), reason, null, null, now));
        ApplicationStatusEvents.publish(events, saved, now);
        return saved;
    }
}
