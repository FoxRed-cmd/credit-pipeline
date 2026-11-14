package ru.vivt.creditpipeline.applications.usecase.service;

import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.port.ApplicationVisibility;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;

/**
 * Правила видимости заявки для текущего пользователя. Вызывается внутри транзакции
 * сценария, поэтому отдельной транзакцией не управляет. Владение проверяется по
 * {@code clientId}: профиль клиента живёт в соседнем модуле.
 */
@Service
public class ApplicationAccessService implements ApplicationVisibility {

    private final CreditApplicationRepository applications;
    private final ClientDirectory clients;

    public ApplicationAccessService(CreditApplicationRepository applications, ClientDirectory clients) {
        this.applications = applications;
        this.clients = clients;
    }

    /** Заявка видна клиенту — только своя, сотруднику — любая, кроме черновика. */
    public CreditApplication requireVisible(long id, CurrentUser account) {
        CreditApplication application = require(id);
        if (!canSee(application, account.id(), account.role())) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    /** Заявка должна принадлежать текущему клиенту; иначе маскируем её под 404. */
    public CreditApplication requireOwned(long id, CurrentUser account) {
        CreditApplication application = require(id);
        if (!owns(application, account.id())) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    /**
     * Те же правила видимости, но по идентификаторам из другого канала: WebSocket уже
     * аутентифицировал соединение и не имеет {@link CurrentUser}.
     */
    @Override
    public boolean isVisible(long applicationId, long userId, String role) {
        Role parsedRole;
        try {
            parsedRole = Role.valueOf(role);
        } catch (IllegalArgumentException | NullPointerException exception) {
            return false;
        }
        return applications
                .findById(applicationId)
                .map(application -> canSee(application, userId, parsedRole))
                .orElse(false);
    }

    private boolean canSee(CreditApplication application, long userId, Role role) {
        return role == Role.CLIENT ? owns(application, userId) : application.status() != ApplicationStatus.DRAFT;
    }

    private CreditApplication require(long id) {
        return applications.findById(id).orElseThrow(ApplicationNotFoundException::new);
    }

    private boolean owns(CreditApplication application, long userId) {
        return clients.findClientIdByUserId(userId)
                .filter(clientId -> clientId.equals(application.clientId()))
                .isPresent();
    }
}
