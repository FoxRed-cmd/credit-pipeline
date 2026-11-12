package ru.vivt.creditpipeline.scoring.api.port;

import java.util.Optional;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;

/** Чтение последнего расчёта заявки соседними модулями (решение, карточка). */
public interface ScoringRunsView {

    Optional<ScoringRunView> findLatest(long applicationId);
}
