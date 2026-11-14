package ru.vivt.creditpipeline.decision.api.port;

import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;
import ru.vivt.creditpipeline.decision.api.model.ManualDecisionRequest;

/**
 * Ручное кредитное решение специалиста по исключению. Записывает решение с
 * {@code mode = MANUAL}, переводит заявку из {@code UNDER_REVIEW} и будит воркфлоу.
 */
public interface MakeManualDecision {

    DecisionSummary decide(long applicationId, ManualDecisionRequest request);
}
