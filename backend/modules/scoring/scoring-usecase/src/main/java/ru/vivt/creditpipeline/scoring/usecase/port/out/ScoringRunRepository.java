package ru.vivt.creditpipeline.scoring.usecase.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringRun;

/** История расчётов по заявке. */
public interface ScoringRunRepository {

    ScoringRun save(ScoringRun run);

    Optional<ScoringRun> findLatest(long applicationId);
}
