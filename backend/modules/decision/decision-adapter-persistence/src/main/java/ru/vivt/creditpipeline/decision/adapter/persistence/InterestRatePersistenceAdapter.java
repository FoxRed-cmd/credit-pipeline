package ru.vivt.creditpipeline.decision.adapter.persistence;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.decision.adapter.persistence.repository.InterestRateJpaRepository;
import ru.vivt.creditpipeline.decision.usecase.port.out.InterestRateRepository;

/** Справочник ставок; диапазоны не пересекаются и меняются только миграцией. */
@Component
class InterestRatePersistenceAdapter implements InterestRateRepository {

    private final InterestRateJpaRepository repository;

    InterestRatePersistenceAdapter(InterestRateJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<BigDecimal> findRateFor(int score) {
        return repository
                .findFirstByScoreMinLessThanEqualAndScoreMaxGreaterThanEqualOrderByScoreMinDesc(score, score)
                .map(rate -> rate.getRate());
    }
}
