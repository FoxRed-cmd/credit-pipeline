package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationApprovedEvent;
import ru.vivt.creditpipeline.applications.api.event.ApplicationDecisionMadeEvent;
import ru.vivt.creditpipeline.applications.api.model.AutomaticDecision;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDecisionFlow;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.DecisionMode;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;

/**
 * Системные переходы из {@code SCORING}: решение принимает модуль решений, а заявка
 * проверяет переход, пишет историю и выставляет срок действия одобрения. Одобрение
 * публикует {@link ApplicationApprovedEvent}: договор формируется в этой же транзакции.
 */
@Service
@Transactional
public class AutomaticDecisionFlowService implements ApplicationDecisionFlow {

    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public AutomaticDecisionFlowService(
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.applications = applications;
        this.history = history;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public void applyAutomaticDecision(long applicationId, AutomaticDecision decision, String reason) {
        CreditApplication application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        ApplicationEvent event = switch (decision) {
            case APPROVE -> ApplicationEvent.APPROVE_AUTOMATICALLY;
            case REJECT -> ApplicationEvent.REJECT_AUTOMATICALLY;
            case REFER -> ApplicationEvent.REFER_TO_OFFICER;
        };
        ApplicationStatus target = ApplicationTransitions.bySystem(application.status(), event)
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Системный переход %s из статуса %s недоступен".formatted(event.code(), application.status())));
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication updated = application.withStatus(target, now);
        if (target == ApplicationStatus.APPROVED || target == ApplicationStatus.REJECTED) {
            updated = updated.withDecisionMode(DecisionMode.AUTO, now);
        }
        CreditApplication saved = applications.save(updated);
        history.append(new StatusHistory(
                null, saved.id(), application.status(), target, event.code(), reason, null, null, now));
        if (target == ApplicationStatus.UNDER_REVIEW) {
            audit.record(ApplicationStatusAudit.bySystem(application, saved, event, reason));
        }
        ApplicationStatusEvents.publish(events, saved, now);
        switch (target) {
            case APPROVED -> {
                events.publishEvent(new ApplicationApprovedEvent(saved.id(), saved.clientId(), saved.number()));
                events.publishEvent(new ApplicationDecisionMadeEvent(
                        saved.id(), saved.clientId(), saved.number(), true, true, reason));
            }
            case REJECTED ->
                events.publishEvent(new ApplicationDecisionMadeEvent(
                        saved.id(), saved.clientId(), saved.number(), false, true, reason));
            default -> {
                // REFER_TO_OFFICER — не финальное решение: письмо о решении не отправляется.
            }
        }
    }
}
