package ru.vivt.creditpipeline.decision.adapter.persistence;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.CreditDecisionEntity;
import ru.vivt.creditpipeline.decision.adapter.persistence.repository.CreditDecisionJpaRepository;
import ru.vivt.creditpipeline.decision.domain.model.CreditDecision;
import ru.vivt.creditpipeline.decision.domain.model.DecisionType;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditDecisionRepository;

/** JPA-адаптер решений: схема decision, application_id без FK на applications. */
@Component
class CreditDecisionPersistenceAdapter implements CreditDecisionRepository {

    private final CreditDecisionJpaRepository repository;

    CreditDecisionPersistenceAdapter(CreditDecisionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public CreditDecision save(CreditDecision decision) {
        CreditDecisionEntity entity = new CreditDecisionEntity(
                decision.applicationId(),
                decision.decision(),
                decision.reason(),
                decision.approvedAmount(),
                decision.approvedTermMonths(),
                decision.interestRate(),
                decision.mode(),
                decision.decidedBy(),
                decision.createdAt());
        return toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public java.util.Optional<CreditDecision> findLatestApproved(long applicationId) {
        return repository
                .findFirstByApplicationIdAndDecisionOrderByIdDesc(applicationId, DecisionType.APPROVED)
                .map(CreditDecisionPersistenceAdapter::toDomain);
    }

    @Override
    public java.util.Optional<CreditDecision> findLatest(long applicationId) {
        return repository
                .findFirstByApplicationIdOrderByCreatedAtDescIdDesc(applicationId)
                .map(CreditDecisionPersistenceAdapter::toDomain);
    }

    private static CreditDecision toDomain(CreditDecisionEntity entity) {
        return new CreditDecision(
                entity.getId(),
                entity.getApplicationId(),
                entity.getDecision(),
                entity.getReason(),
                entity.getApprovedAmount(),
                entity.getApprovedTermMonths(),
                entity.getInterestRate(),
                entity.getMode(),
                entity.getDecidedBy(),
                entity.getCreatedAt());
    }
}
