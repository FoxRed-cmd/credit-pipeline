package ru.vivt.creditpipeline.scoring.adapter.persistence;

import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.scoring.adapter.persistence.entity.ScoringRunEntity;
import ru.vivt.creditpipeline.scoring.adapter.persistence.repository.ScoringRunJpaRepository;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringFactors;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringRun;
import ru.vivt.creditpipeline.scoring.usecase.port.out.ScoringRunRepository;

/** JPA-адаптер истории расчётов; карта ответа БКИ хранится в JSONB. */
@Component
class ScoringRunPersistenceAdapter implements ScoringRunRepository {

    private final ScoringRunJpaRepository repository;

    ScoringRunPersistenceAdapter(ScoringRunJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public ScoringRun save(ScoringRun run) {
        ScoringRunEntity entity = new ScoringRunEntity(
                run.applicationId(),
                run.score(),
                run.pdn(),
                run.monthlyPayment(),
                run.factors().creditHistory(),
                run.factors().income(),
                run.factors().employment(),
                run.factors().other(),
                run.bureauSummary(),
                run.modelVersion(),
                run.createdBy(),
                run.createdAt());
        return toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public Optional<ScoringRun> findLatest(long applicationId) {
        return repository
                .findFirstByApplicationIdOrderByCreatedAtDescIdDesc(applicationId)
                .map(ScoringRunPersistenceAdapter::toDomain);
    }

    @Override
    public void recordRecommendation(long scoringRunId, String recommendation, String reason) {
        repository.findById(scoringRunId).ifPresent(entity -> {
            entity.recordRecommendation(recommendation, reason);
            repository.saveAndFlush(entity);
        });
    }

    private static ScoringRun toDomain(ScoringRunEntity entity) {
        return new ScoringRun(
                entity.getId(),
                entity.getApplicationId(),
                entity.getScore(),
                entity.getPdn(),
                entity.getMonthlyPayment(),
                new ScoringFactors(
                        entity.getFactorCreditHistory(),
                        entity.getFactorIncome(),
                        entity.getFactorEmployment(),
                        entity.getFactorOther()),
                entity.getBureauSummary(),
                entity.getRecommendation(),
                entity.getRecommendationReason(),
                entity.getModelVersion(),
                entity.getCreatedBy(),
                entity.getCreatedAt());
    }
}
