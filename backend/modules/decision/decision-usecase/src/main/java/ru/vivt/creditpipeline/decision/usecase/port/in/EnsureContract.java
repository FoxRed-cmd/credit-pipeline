package ru.vivt.creditpipeline.decision.usecase.port.in;

import ru.vivt.creditpipeline.decision.api.model.ContractSummary;

/**
 * Формирование договора при переходе заявки в {@code APPROVED}. Вызывается синхронно в
 * транзакции перехода, поэтому договор и статус коммитятся вместе. Повторный вызов
 * возвращает уже созданный договор.
 */
public interface EnsureContract {

    ContractSummary ensure(long applicationId);
}
