package ru.vivt.creditpipeline.decision.usecase.service;

import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;

/** Перевод доменного решения в контракт модуля: один маппинг для всех сценариев. */
final class DecisionSummaries {

    static DecisionSummary from(CreditDecision decision, String decidedBy) {
        return new DecisionSummary(
                decision.decision().name(),
                decision.reason(),
                decision.mode().name(),
                decision.approvedAmount(),
                decision.approvedTermMonths(),
                decision.interestRate(),
                decidedBy,
                decision.createdAt());
    }

    private DecisionSummaries() {}
}
