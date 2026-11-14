package ru.vivt.creditpipeline.decision.usecase.service;

import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.domain.model.CreditContract;

/** Перевод доменного договора в контракт модуля: один маппинг для всех сценариев. */
final class ContractSummaries {

    static ContractSummary from(CreditContract contract) {
        return new ContractSummary(
                contract.id(),
                contract.applicationId(),
                contract.number(),
                contract.amount(),
                contract.termMonths(),
                contract.interestRate(),
                contract.monthlyPayment(),
                contract.firstPaymentDate(),
                contract.createdAt(),
                contract.signedAt());
    }

    private ContractSummaries() {}
}
