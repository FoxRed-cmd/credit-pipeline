package ru.vivt.creditpipeline.decision.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.decision.api.error.ContractNotFoundException;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.domain.model.CreditContract;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;
import ru.vivt.creditpipeline.decision.domain.model.DecisionMode;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditContractRepository;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditDecisionRepository;

/** Договор из одобренного решения: условия, номер, идемпотентность и подпись. */
class ContractServiceTest {

    private static final OffsetDateTime DECIDED_AT = OffsetDateTime.of(2026, 11, 14, 12, 30, 0, 0, ZoneOffset.UTC);

    private final InMemoryContracts contracts = new InMemoryContracts();
    private final InMemoryDecisions decisions = new InMemoryDecisions(approvedDecision());
    private final EnsureContractService ensure =
            new EnsureContractService(contracts, decisions, year -> "ДК-%d-%06d".formatted(year, 7));
    private final ContractSigningService signing = new ContractSigningService(contracts);
    private final ContractQueryService query = new ContractQueryService(contracts);

    @Test
    void contractCopiesApprovedDecisionTermsAndAnnuityPayment() {
        ContractSummary contract = ensure.ensure(42);

        assertThat(contract.contractNumber()).isEqualTo("ДК-2026-000007");
        assertThat(contract.amount()).isEqualByComparingTo("450000.00");
        assertThat(contract.termMonths()).isEqualTo(36);
        assertThat(contract.interestRate()).isEqualByComparingTo("18.50");
        assertThat(contract.monthlyPayment()).isEqualByComparingTo("16381.67");
        assertThat(contract.firstPaymentDate()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(contract.createdAt()).isEqualTo(DECIDED_AT);
        assertThat(contract.signedAt()).isNull();
        assertThat(query.findByApplicationId(42)).contains(contract);
    }

    @Test
    void repeatedEnsureReturnsTheSameContract() {
        ContractSummary first = ensure.ensure(42);
        ContractSummary second = ensure.ensure(42);

        assertThat(second).isEqualTo(first);
        assertThat(contracts.saved).hasSize(1);
    }

    @Test
    void markSignedStoresTheFirstSignatureOnly() {
        ensure.ensure(42);
        OffsetDateTime signedAt = DECIDED_AT.plusDays(2);

        ContractSummary signed = signing.markSigned(42, signedAt);
        ContractSummary again = signing.markSigned(42, signedAt.plusHours(1));

        assertThat(signed.signedAt()).isEqualTo(signedAt);
        assertThat(again.signedAt()).isEqualTo(signedAt);
        assertThat(contracts.saved).hasSize(1);
    }

    @Test
    void signingWithoutContractIsNotFound() {
        assertThatThrownBy(() -> signing.markSigned(99, DECIDED_AT)).isInstanceOf(ContractNotFoundException.class);
    }

    private static CreditDecision approvedDecision() {
        return new CreditDecision(
                5L,
                42L,
                DecisionType.APPROVED,
                "автоодобрение",
                new BigDecimal("450000.00"),
                36,
                new BigDecimal("18.50"),
                DecisionMode.AUTO,
                null,
                DECIDED_AT);
    }

    private static final class InMemoryContracts implements CreditContractRepository {

        private final List<CreditContract> saved = new ArrayList<>();
        private long nextId = 1;

        @Override
        public Optional<CreditContract> findByApplicationId(long applicationId) {
            return saved.stream()
                    .filter(contract -> contract.applicationId() == applicationId)
                    .findFirst();
        }

        @Override
        public CreditContract save(CreditContract contract) {
            CreditContract stored = contract.id() != null
                    ? contract
                    : new CreditContract(
                            nextId++,
                            contract.applicationId(),
                            contract.decisionId(),
                            contract.number(),
                            contract.amount(),
                            contract.termMonths(),
                            contract.interestRate(),
                            contract.monthlyPayment(),
                            contract.firstPaymentDate(),
                            contract.createdAt(),
                            contract.signedAt());
            saved.removeIf(existing -> existing.applicationId() == stored.applicationId());
            saved.add(stored);
            return stored;
        }
    }

    private record InMemoryDecisions(CreditDecision decision) implements CreditDecisionRepository {

        @Override
        public CreditDecision save(CreditDecision ignored) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<CreditDecision> findLatestApproved(long applicationId) {
            return decision.applicationId() == applicationId ? Optional.of(decision) : Optional.empty();
        }

        @Override
        public Optional<CreditDecision> findLatest(long applicationId) {
            return findLatestApproved(applicationId);
        }
    }
}
