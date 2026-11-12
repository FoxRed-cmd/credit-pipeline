package ru.vivt.creditpipeline.decision.usecase.port.out;

import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;

/** Сохранение кредитных решений в схеме decision. */
public interface CreditDecisionRepository {

    CreditDecision save(CreditDecision decision);
}
