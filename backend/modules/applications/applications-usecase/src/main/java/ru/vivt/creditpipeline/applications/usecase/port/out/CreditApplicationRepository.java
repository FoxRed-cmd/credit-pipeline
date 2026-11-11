package ru.vivt.creditpipeline.applications.usecase.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationPage;

/** Исходящий порт заявок. */
public interface CreditApplicationRepository {

    Optional<CreditApplication> findById(long id);

    CreditApplication save(CreditApplication application);

    ApplicationPage find(ApplicationSearchCriteria criteria);
}
