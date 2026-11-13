package ru.vivt.creditpipeline.scoring.usecase.port.in;

import ru.vivt.creditpipeline.scoring.api.model.ScoringStepResult;

/** Рассчитать скоринг заявки, находящейся в статусе {@code SCORING}. */
public interface RunScoring {

    /**
     * Считает балл, если заявка ещё в {@code SCORING}. Повтор после коммита возвращает
     * {@link ScoringStepResult#NOT_APPLICABLE}, если конвейер уже ушёл дальше.
     */
    ScoringStepResult run(long applicationId);
}
