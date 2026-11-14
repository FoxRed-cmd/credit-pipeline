package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/** Отказ клиента от одобренного предложения: {@code APPROVED → CANCELLED}. */
public interface DeclineContractUseCase {

    CreditApplication decline(long applicationId, String reason);
}
