package ru.vivt.creditpipeline.decision.usecase.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;

/** Сохранение кредитных решений в схеме decision. */
public interface CreditDecisionRepository {

    CreditDecision save(CreditDecision decision);

    /** Последнее одобренное решение заявки: из него формируется договор. */
    Optional<CreditDecision> findLatestApproved(long applicationId);
}
