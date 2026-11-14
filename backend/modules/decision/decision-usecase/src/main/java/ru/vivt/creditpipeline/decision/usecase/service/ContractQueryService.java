package ru.vivt.creditpipeline.decision.usecase.service;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.api.port.ContractQuery;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditContractRepository;

/** Чтение договора заявки для карточки и печати. */
@Service
@Transactional(readOnly = true)
public class ContractQueryService implements ContractQuery {

    private final CreditContractRepository contracts;

    public ContractQueryService(CreditContractRepository contracts) {
        this.contracts = contracts;
    }

    @Override
    public Optional<ContractSummary> findByApplicationId(long applicationId) {
        return contracts.findByApplicationId(applicationId).map(ContractSummaries::from);
    }
}
