package ru.vivt.creditpipeline.decision.usecase.service;

import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.decision.api.error.ContractNotFoundException;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.api.port.ContractSigning;
import ru.vivt.creditpipeline.decision.domain.model.CreditContract;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditContractRepository;

/**
 * Подпись фиксируется один раз: повторный вызов возвращает сохранённое время и не сдвигает
 * его. Подписанный договор не меняется, поэтому обновляется только {@code signed_at}.
 */
@Service
@Transactional
public class ContractSigningService implements ContractSigning {

    private final CreditContractRepository contracts;

    public ContractSigningService(CreditContractRepository contracts) {
        this.contracts = contracts;
    }

    @Override
    public ContractSummary markSigned(long applicationId, OffsetDateTime signedAt) {
        CreditContract contract =
                contracts.findByApplicationId(applicationId).orElseThrow(ContractNotFoundException::new);
        if (contract.signedAt() != null) {
            return ContractSummaries.from(contract);
        }
        return ContractSummaries.from(contracts.save(contract.withSignature(signedAt)));
    }
}
