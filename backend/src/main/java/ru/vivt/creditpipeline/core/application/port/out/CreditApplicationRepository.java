package ru.vivt.creditpipeline.core.application.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.core.application.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

/** Исходящий порт заявок. */
public interface CreditApplicationRepository {

    Optional<CreditApplication> findById(long id);

    CreditApplication save(CreditApplication application);

    ApplicationPage find(ApplicationSearchCriteria criteria);
}
