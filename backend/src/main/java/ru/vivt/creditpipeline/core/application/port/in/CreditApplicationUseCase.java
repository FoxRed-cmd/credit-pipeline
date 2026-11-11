package ru.vivt.creditpipeline.core.application.port.in;

import ru.vivt.creditpipeline.core.application.command.CreateApplicationCommand;
import ru.vivt.creditpipeline.core.application.command.UpdateApplicationCommand;
import ru.vivt.creditpipeline.core.application.command.UpsertBorrowerProfileCommand;
import ru.vivt.creditpipeline.core.application.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.core.application.result.ApplicationCard;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

/** Входной порт сценариев работы с заявкой. */
public interface CreditApplicationUseCase {

    CreditApplication create(CreateApplicationCommand command);

    ApplicationPage list(ListApplicationsQuery query);

    ApplicationCard get(long id);

    CreditApplication update(long id, UpdateApplicationCommand command);

    BorrowerProfile upsertBorrowerProfile(long id, UpsertBorrowerProfileCommand command);

    CreditApplication submit(long id);
}
