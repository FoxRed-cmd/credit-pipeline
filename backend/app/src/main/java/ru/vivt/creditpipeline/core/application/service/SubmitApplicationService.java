package ru.vivt.creditpipeline.core.application.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.error.BorrowerProfileRequiredException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent;
import ru.vivt.creditpipeline.core.application.port.in.SubmitApplicationUseCase;
import ru.vivt.creditpipeline.core.application.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.core.application.port.out.ClientRepository;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.domain.model.ApplicationEvent;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;
import ru.vivt.creditpipeline.core.domain.service.ApplicationTransitions;
import ru.vivt.creditpipeline.core.error.ProfileRequiredException;

@Service
@Transactional
public class SubmitApplicationService implements SubmitApplicationUseCase {

    private final CurrentUserService currentUserService;
    private final ApplicationAccessService access;
    private final ClientRepository clients;
    private final CreditApplicationRepository applications;
    private final BorrowerProfileRepository borrowerProfiles;
    private final StatusHistoryRepository history;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public SubmitApplicationService(
            CurrentUserService currentUserService,
            ApplicationAccessService access,
            ClientRepository clients,
            CreditApplicationRepository applications,
            BorrowerProfileRepository borrowerProfiles,
            StatusHistoryRepository history,
            ApplicationEventPublisher events,
            Clock clock) {
        this.currentUserService = currentUserService;
        this.access = access;
        this.clients = clients;
        this.applications = applications;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public CreditApplication submit(long id) {
        CurrentUser account = currentUserService.requireCurrentUser();
        CreditApplication application = access.requireOwned(id, account);

        ApplicationStatus from = application.status();
        ApplicationStatus target = ApplicationTransitions.byUser(from, ApplicationEvent.SUBMIT, account.role())
                .orElseThrow(() -> new InvalidStatusTransitionException("Переход %s из статуса %s недоступен для %s"
                        .formatted(ApplicationEvent.SUBMIT.code(), from, account.role())));

        if (clients.findByUserId(account.id()).isEmpty()) {
            throw new ProfileRequiredException();
        }
        if (borrowerProfiles.findByApplicationId(id).isEmpty()) {
            throw new BorrowerProfileRequiredException();
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        CreditApplication saved = applications.save(application.withStatus(target, now));
        history.append(new StatusHistory(
                null, saved.id(), from, target, ApplicationEvent.SUBMIT.code(), null, account.email(), now));
        events.publishEvent(new ApplicationSubmittedEvent(saved.id()));
        // Слушатель документов синхронно двигает статус дальше по конвейеру; отдаём актуальный.
        return applications.findById(saved.id()).orElseThrow();
    }
}
