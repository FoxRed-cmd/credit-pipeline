package ru.vivt.creditpipeline.core.application.service;

import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.Role;

/**
 * Правила видимости заявки для текущего пользователя. Вызывается внутри транзакции
 * сценария, поэтому отдельной транзакцией не управляет.
 */
@Service
public class ApplicationAccessService {

    private final CreditApplicationRepository applications;

    public ApplicationAccessService(CreditApplicationRepository applications) {
        this.applications = applications;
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

    private static boolean owns(CreditApplication application, CurrentUser account) {
        return application.client().user().id().equals(account.id());
    }
}
