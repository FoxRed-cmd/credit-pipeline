package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.port.ApplicationEscalation;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;

/**
 * Эскалация технического сбоя шага (спека 01 §3.1): системный переход {@code ESCALATE}
 * из {@code DOCUMENT_CHECK} или {@code SCORING} в {@code UNDER_REVIEW}. В историю и аудит
 * попадает код шага, а не текст исключения: стектрейсы и персональные данные не
 * сохраняются. Повтор активности после коммита не создаёт второй переход.
 */
@Service
@Transactional
public class ApplicationEscalationService implements ApplicationEscalation {

    private static final String REASON_TEMPLATE =
            "Технический сбой шага %s: заявка переведена в очередь исключений";

    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public ApplicationEscalationService(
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
    public void escalate(long applicationId, String step) {
        if (step == null || step.isBlank()) {
            throw new IllegalArgumentException("Не указан шаг конвейера для эскалации");
        }
        CreditApplication application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        if (application.status() == ApplicationStatus.UNDER_REVIEW) {
            // Повтор активности после коммита: заявка уже в очереди исключений.
            return;
        }
        ApplicationStatus target = ApplicationTransitions.bySystem(application.status(), ApplicationEvent.ESCALATE)
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Системный переход escalate из статуса %s недоступен".formatted(application.status())));
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = applications.save(application.withStatus(target, now));
        String reason = REASON_TEMPLATE.formatted(step);
        history.append(new StatusHistory(
                null,
                saved.id(),
                application.status(),
                target,
                ApplicationEvent.ESCALATE.code(),
                reason,
                null,
                null,
                now));
        audit.record(ApplicationStatusAudit.bySystem(application, saved, ApplicationEvent.ESCALATE, reason));
        ApplicationStatusEvents.publish(events, saved, now);
    }
}
