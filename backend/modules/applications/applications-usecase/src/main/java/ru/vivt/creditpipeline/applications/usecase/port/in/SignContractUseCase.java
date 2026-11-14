package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.decision.api.model.ContractSummary;

/** Подписание договора клиентом: предусловие — действующее подтверждение личности. */
public interface SignContractUseCase {

    ContractSummary sign(long applicationId);
}
