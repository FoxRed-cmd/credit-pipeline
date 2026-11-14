package ru.vivt.creditpipeline.decision.api.port;

import java.time.OffsetDateTime;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;

/**
 * Фиксация подписи клиента. Повторный вызов возвращает уже сохранённый договор и не меняет
 * время подписания.
 */
public interface ContractSigning {

    ContractSummary markSigned(long applicationId, OffsetDateTime signedAt);
}
