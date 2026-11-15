package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.BorrowerProfileRequiredException;
import ru.vivt.creditpipeline.applications.api.error.DocumentsRequiredException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentPackage;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.in.SubmitApplicationUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.clients.api.error.ProfileRequiredException;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;

@Service
@Transactional
public class SubmitApplicationService implements SubmitApplicationUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final ClientDirectory clients;
    private final CreditApplicationRepository applications;
    private final BorrowerProfileRepository borrowerProfiles;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final ApplicationDocumentPackage documentPackage;
    private final AuditRecorder audit;
    private final Clock clock;

    public SubmitApplicationService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            ClientDirectory clients,
            CreditApplicationRepository applications,
            BorrowerProfileRepository borrowerProfiles,
            StatusHistoryRepository history,
            ApplicationEventPublisher events,
            ApplicationDocumentPackage documentPackage,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.clients = clients;
        this.applications = applications;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
        this.events = events;
        this.documentPackage = documentPackage;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public CreditApplication submit(long id) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireOwned(id, account);

        ApplicationStatus from = application.status();
        ApplicationStatus target = ApplicationTransitions.byUser(
                        from, ApplicationEvent.SUBMIT, account.role().name())
                .orElseThrow(() -> new InvalidStatusTransitionException("Переход %s из статуса %s недоступен для %s"
                        .formatted(ApplicationEvent.SUBMIT.code(), from, account.role())));

        if (clients.findByUserId(account.id()).isEmpty()) {
            throw new ProfileRequiredException();
        }
        if (borrowerProfiles.findByApplicationId(id).isEmpty()) {
            throw new BorrowerProfileRequiredException();
        }
        // Полный пакет собирается до отправки: после неё клиент видит только ручные запросы банка.
        var missing = documentPackage.missingTypes(id);
        if (!missing.isEmpty()) {
            throw new DocumentsRequiredException(missing);
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(new StatusHistory(
                null,
                saved.id(),
                from,
                target,
                ApplicationEvent.SUBMIT.code(),
                null,
                account.id(),
                account.email(),
                now));
        audit.record(ApplicationStatusAudit.byUser(account, application, saved, ApplicationEvent.SUBMIT, null));
        events.publishEvent(new ApplicationSubmittedEvent(saved.id()));
        ApplicationStatusEvents.publish(events, saved, now);
        // Конвейер запускает outbox-команда; ответ не ждёт проверки документов (ADR 0018).
        return saved;
    }
}
