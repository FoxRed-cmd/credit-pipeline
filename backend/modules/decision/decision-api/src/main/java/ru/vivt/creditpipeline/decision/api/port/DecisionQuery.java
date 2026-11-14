package ru.vivt.creditpipeline.decision.api.port;

import java.util.Optional;
import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;

/** Чтение последнего кредитного решения заявки для карточки. Реализуется модулем решений. */
public interface DecisionQuery {

    Optional<DecisionSummary> findLatest(long applicationId);
}
