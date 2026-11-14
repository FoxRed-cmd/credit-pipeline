package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;

/** Пересчёт скоринга специалистом: {@code UNDER_REVIEW → SCORING → решение правил}. */
public interface RerunScoringUseCase {

    /** Новый расчёт и решение правил по нему; результат — только что сохранённый расчёт. */
    ScoringRunView rerun(long applicationId);
}
