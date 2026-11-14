package ru.vivt.creditpipeline.decision.usecase.service;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.domain.model.CreditContract;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;
import ru.vivt.creditpipeline.decision.domain.service.AnnuitySchedule;
import ru.vivt.creditpipeline.decision.usecase.port.in.EnsureContract;
import ru.vivt.creditpipeline.decision.usecase.port.out.ContractNumberGenerator;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditContractRepository;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditDecisionRepository;

/**
 * Договор формируется из одобренного решения: сумма, срок и ставка — из решения, платёж —
 * по аннуитету, первый платёж — через месяц после решения (спека 02 §2.9). Повторный
 * вызов возвращает уже созданный договор.
 */
@Service
@Transactional
public class EnsureContractService implements EnsureContract {

    private final CreditContractRepository contracts;
    private final CreditDecisionRepository decisions;
    private final ContractNumberGenerator numbers;

    public EnsureContractService(
            CreditContractRepository contracts, CreditDecisionRepository decisions, ContractNumberGenerator numbers) {
        this.contracts = contracts;
        this.decisions = decisions;
        this.numbers = numbers;
    }

    @Override
    public ContractSummary ensure(long applicationId) {
        CreditContract existing = contracts.findByApplicationId(applicationId).orElse(null);
        if (existing != null) {
            return ContractSummaries.from(existing);
        }
        CreditDecision decision = decisions
                .findLatestApproved(applicationId)
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет одобренного решения для договора".formatted(applicationId)));
        int termMonths = decision.approvedTermMonths();
        BigDecimal amount = decision.approvedAmount();
        BigDecimal rate = decision.interestRate();
        CreditContract contract = new CreditContract(
                null,
                applicationId,
                decision.id(),
                numbers.next(decision.createdAt().getYear()),
                amount,
                termMonths,
                rate,
                AnnuitySchedule.monthlyPayment(amount, termMonths, rate),
                decision.createdAt().toLocalDate().plusMonths(1),
                decision.createdAt(),
                null);
        return ContractSummaries.from(contracts.save(contract));
    }
}
