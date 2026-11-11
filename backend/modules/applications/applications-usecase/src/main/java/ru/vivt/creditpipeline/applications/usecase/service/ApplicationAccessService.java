package ru.vivt.creditpipeline.applications.usecase.service;

import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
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
public class ApplicationAccessService {

    private final CreditApplicationRepository applications;
    private final ClientDirectory clients;

    public ApplicationAccessService(CreditApplicationRepository applications, ClientDirectory clients) {
        this.applications = applications;
        this.clients = clients;
    }

    /** Заявка видна клиенту — только своя, сотруднику — любая, кроме черновика. */
    public CreditApplication requireVisible(long id, CurrentUser account) {
        CreditApplication application = require(id);
        if (account.role() == Role.CLIENT) {
            if (!owns(application, account)) {
                throw new ApplicationNotFoundException();
            }
        } else if (application.status() == ApplicationStatus.DRAFT) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    /** Заявка должна принадлежать текущему клиенту; иначе маскируем её под 404. */
    public CreditApplication requireOwned(long id, CurrentUser account) {
        CreditApplication application = require(id);
        if (!owns(application, account)) {
            throw new ApplicationNotFoundException();
        }
        return application;
    }

    private CreditApplication require(long id) {
        return applications.findById(id).orElseThrow(ApplicationNotFoundException::new);
    }

    private boolean owns(CreditApplication application, CurrentUser account) {
        return clients.findClientIdByUserId(account.id())
                .filter(clientId -> clientId.equals(application.clientId()))
                .isPresent();
    }
}
