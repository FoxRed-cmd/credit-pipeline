package ru.vivt.creditpipeline.decision.api.port;

import java.util.Optional;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;

/** Чтение договора заявки. Реализуется модулем решений. */
public interface ContractQuery {

    Optional<ContractSummary> findByApplicationId(long applicationId);
}
