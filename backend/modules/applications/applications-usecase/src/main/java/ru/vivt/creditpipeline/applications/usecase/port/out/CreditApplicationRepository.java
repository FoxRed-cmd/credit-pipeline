package ru.vivt.creditpipeline.applications.usecase.port.out;

import java.time.OffsetDateTime;
import java.util.Optional;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.query.ApplicationSearchCriteria;

/** Исходящий порт заявок. */
public interface CreditApplicationRepository {

    Optional<CreditApplication> findById(long id);

    CreditApplication save(CreditApplication application);

    ApplicationRows find(ApplicationSearchCriteria criteria);

    boolean hasIssuedSince(long clientId, OffsetDateTime since);

    boolean hasRejectedSince(long clientId, OffsetDateTime since);
}
