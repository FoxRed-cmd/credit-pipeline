package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.applications.api.event.DocumentsRequestedEvent;
import ru.vivt.creditpipeline.applications.api.model.DocumentTypeLabels;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationDocumentPolicy;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;

/**
 * Системные переходы вокруг документов: автопроверка пакета, запрос недостающих файлов,
 * повторная отправка и запуск скоринга. Вызывается слушателями модуля документов.
 */
@Service
@Transactional
public class ApplicationDocumentFlowService implements ApplicationDocumentFlow {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final ClientDirectory clients;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final AuditRecorder audit;
    private final Clock clock;

    public ApplicationDocumentFlowService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            ClientDirectory clients,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ApplicationEventPublisher events,
            AuditRecorder audit,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.clients = clients;
        this.applications = applications;
        this.history = history;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public long requireUploadAllowed(long applicationId) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireOwned(applicationId, account);
        if (!ApplicationDocumentPolicy.canUpload(application.status())) {
            throw new InvalidStatusTransitionException(
                    "Загрузка документов недоступна в статусе %s".formatted(application.status()));
        }
        return account.id();
    }

    @Override
    public void requireDeleteAllowed(long applicationId) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireOwned(applicationId, account);
        if (!ApplicationDocumentPolicy.canDelete(application.status())) {
            throw new InvalidStatusTransitionException(
                    "Удаление документов доступно только в DRAFT и NEEDS_DOCUMENTS, сейчас %s"
                            .formatted(application.status()));
        }
    }

    @Override
    public void requireVisible(long applicationId) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        access.requireVisible(applicationId, account);
    }

    @Override
    public void startDocumentCheck(long applicationId) {
        applications.findById(applicationId).ifPresent(application -> {
            if (application.status() == ApplicationStatus.SUBMITTED) {
                transition(application, ApplicationEvent.AUTO_CHECK, null);
            }
        });
    }

    @Override
    public void finishDocumentCheck(long applicationId, List<String> missingTypes) {
        applications.findById(applicationId).ifPresent(application -> {
            if (application.status() != ApplicationStatus.DOCUMENT_CHECK) {
                return;
            }
            if (missingTypes.isEmpty()) {
                transition(application, ApplicationEvent.START_SCORING, null);
                return;
            }
            CreditApplication requested = transition(
                    application,
                    ApplicationEvent.REQUEST_DOCUMENTS,
                    "Не хватает документов: " + DocumentTypeLabels.list(missingTypes));
            events.publishEvent(new DocumentsRequestedEvent(
                    requested.id(), clientUserId(requested), requested.number(), List.copyOf(missingTypes)));
        });
    }

    @Override
    public void documentUploaded(long applicationId, boolean packageComplete) {
        if (!packageComplete) {
            return;
        }
        applications.findById(applicationId).ifPresent(application -> {
            if (application.status() != ApplicationStatus.NEEDS_DOCUMENTS) {
                return;
            }
            transition(application, ApplicationEvent.RESUBMIT, null);
            events.publishEvent(new ApplicationSubmittedEvent(applicationId));
        });
    }

    @Override
    public boolean awaitingDocuments(long applicationId) {
        return applications
                .findById(applicationId)
                .map(application -> application.status() == ApplicationStatus.NEEDS_DOCUMENTS)
                .orElse(false);
    }

    @Override
    public long requireOwnerUserId(long applicationId) {
        CreditApplication application =
                applications.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
        return clientUserId(application);
    }

    /** Получатель уведомления — учётная запись владельца заявки, а не сам клиентский профиль. */
    private long clientUserId(CreditApplication application) {
        return clients.findById(application.clientId())
                .map(ClientProfile::userId)
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет клиента %d".formatted(application.id(), application.clientId())));
    }

    private CreditApplication transition(CreditApplication application, ApplicationEvent event, String comment) {
        ApplicationStatus target = ApplicationTransitions.bySystem(application.status(), event)
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Системный переход %s из статуса %s недоступен".formatted(event.code(), application.status())));
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(new StatusHistory(
                null, saved.id(), application.status(), target, event.code(), comment, null, null, now));
        audit.record(ApplicationStatusAudit.bySystem(application, saved, event, comment));
        ApplicationStatusEvents.publish(events, saved, now);
        return saved;
    }
}
