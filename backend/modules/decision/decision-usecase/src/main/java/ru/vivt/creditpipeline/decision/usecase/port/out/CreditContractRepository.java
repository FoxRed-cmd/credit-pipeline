package ru.vivt.creditpipeline.decision.usecase.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.decision.domain.model.CreditContract;

/** Сохранение договоров в схеме decision. */
public interface CreditContractRepository {

    Optional<CreditContract> findByApplicationId(long applicationId);

    CreditContract save(CreditContract contract);
}
