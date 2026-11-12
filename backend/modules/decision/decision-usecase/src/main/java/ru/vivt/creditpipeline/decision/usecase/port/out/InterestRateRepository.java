package ru.vivt.creditpipeline.decision.usecase.port.out;

import java.math.BigDecimal;
import java.util.Optional;

/** Чтение справочника ставок по скоринговому диапазону. */
public interface InterestRateRepository {

    Optional<BigDecimal> findRateFor(int score);
}
