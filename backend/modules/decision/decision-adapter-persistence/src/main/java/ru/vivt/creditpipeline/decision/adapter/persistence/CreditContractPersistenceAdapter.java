package ru.vivt.creditpipeline.decision.adapter.persistence;

import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.decision.adapter.persistence.entity.CreditContractEntity;
import ru.vivt.creditpipeline.decision.adapter.persistence.mapper.CreditContractPersistenceMapper;
import ru.vivt.creditpipeline.decision.adapter.persistence.repository.CreditContractJpaRepository;
import ru.vivt.creditpipeline.decision.domain.model.CreditContract;
import ru.vivt.creditpipeline.decision.usecase.port.out.CreditContractRepository;

/** JPA-адаптер договоров: схема decision, application_id без FK на applications. */
@Component
class CreditContractPersistenceAdapter implements CreditContractRepository {

    private final CreditContractJpaRepository repository;
    private final CreditContractPersistenceMapper mapper;

    CreditContractPersistenceAdapter(CreditContractJpaRepository repository, CreditContractPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<CreditContract> findByApplicationId(long applicationId) {
        return repository.findByApplicationId(applicationId).map(mapper::toDomain);
    }

    @Override
    public CreditContract save(CreditContract contract) {
        CreditContractEntity entity;
        if (contract.id() == null) {
            entity = new CreditContractEntity(
                    contract.applicationId(),
                    contract.decisionId(),
                    contract.number(),
                    contract.amount(),
                    contract.monthlyPayment(),
                    contract.termMonths(),
                    contract.interestRate(),
                    contract.firstPaymentDate(),
                    contract.createdAt(),
                    contract.signedAt());
        } else {
            entity = repository
                    .findById(contract.id())
                    .orElseThrow(() -> new IllegalStateException(
                            "Договор %d не найден при сохранении подписи".formatted(contract.id())));
            if (entity.getSignedAt() == null && contract.signedAt() != null) {
                entity.sign(contract.signedAt());
            }
        }
        return mapper.toDomain(repository.saveAndFlush(entity));
    }
}
