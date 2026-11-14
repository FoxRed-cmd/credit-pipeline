package ru.vivt.creditpipeline.decision.adapter.persistence;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.decision.adapter.persistence.repository.CreditDecisionJpaRepository;
import ru.vivt.creditpipeline.decision.api.port.DecisionStatistics;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;

/** Сумма одобренных кредитов для дашборда; читает только схему decision. */
@Component
class CreditDecisionStatisticsAdapter implements DecisionStatistics {

    private final CreditDecisionJpaRepository repository;

    CreditDecisionStatisticsAdapter(CreditDecisionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public BigDecimal approvedAmountSum() {
        return repository.sumApprovedAmount(DecisionType.APPROVED);
    }
}
