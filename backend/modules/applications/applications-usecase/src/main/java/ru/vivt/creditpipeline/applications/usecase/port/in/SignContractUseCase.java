package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.usecase.result.ContractView;

/** Подписание договора клиентом: предусловие — действующее подтверждение личности. */
public interface SignContractUseCase {

    ContractView sign(long applicationId);
}
