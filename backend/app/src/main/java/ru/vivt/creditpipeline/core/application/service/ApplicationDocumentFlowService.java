package ru.vivt.creditpipeline.core.application.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.applications.api.event.DocumentsRequestedEvent;
import ru.vivt.creditpipeline.core.api.DocumentTypeLabels;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;
import ru.vivt.creditpipeline.core.domain.service.ApplicationTransitions;

/**
 * Системные переходы вокруг документов: автопроверка пакета, запрос недостающих файлов,
 * повторная отправка и запуск скоринга. Вызывается слушателями модуля документов.
 */
@Service
@Transactional
public class ApplicationDocumentFlowService implements ApplicationDocumentFlow {

    private static final List<ApplicationStatus> UPLOAD_STATUSES = List.of(
            ApplicationStatus.DRAFT,
            ApplicationStatus.SUBMITTED,
            ApplicationStatus.DOCUMENT_CHECK,
            ApplicationStatus.NEEDS_DOCUMENTS,
            ApplicationStatus.UNDER_REVIEW);

    private static final List<ApplicationStatus> DELETE_STATUSES =
            List.of(ApplicationStatus.DRAFT, ApplicationStatus.NEEDS_DOCUMENTS);

    private final CurrentUserService currentUserService;
    private final ApplicationAccessService access;
    private final CreditApplicationRepository applications;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ApplicationDocumentFlowService(
            CurrentUserService currentUserService,
            ApplicationAccessService access,
            CreditApplicationRepository applications,
            StatusHistoryRepository history,
            ApplicationEventPublisher events,
            Clock clock) {
        this.currentUserService = currentUserService;
        this.access = access;
        this.applications = applications;
        this.history = history;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public long requireUploadAllowed(long applicationId) {
        CurrentUser account = currentUserService.requireCurrentUser();
        CreditApplication application = access.requireOwned(applicationId, account);
        if (!UPLOAD_STATUSES.contains(application.status())) {
            throw new InvalidStatusTransitionException(
                    "Загрузка документов недоступна в статусе %s".formatted(application.status()));
        }
        return account.id();
    }

    @Override
    public void requireDeleteAllowed(long applicationId) {
        CurrentUser account = currentUserService.requireCurrentUser();
        CreditApplication application = access.requireOwned(applicationId, account);
        if (!DELETE_STATUSES.contains(application.status())) {
            throw new InvalidStatusTransitionException(
                    "Удаление документов доступно только в DRAFT и NEEDS_DOCUMENTS, сейчас %s"
                            .formatted(application.status()));
        }
    }

    @Override
    public void requireVisible(long applicationId) {
        CurrentUser account = currentUserService.requireCurrentUser();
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
                    requested.id(), requested.client().user().id(), requested.number(), List.copyOf(missingTypes)));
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

    private CreditApplication transition(CreditApplication application, ApplicationEvent event, String comment) {
        ApplicationStatus target = ApplicationTransitions.bySystem(application.status(), event)
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Системный переход %s из статуса %s недоступен".formatted(event.code(), application.status())));
        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(
                new StatusHistory(null, saved.id(), application.status(), target, event.code(), comment, null, now));
        return saved;
    }
}
