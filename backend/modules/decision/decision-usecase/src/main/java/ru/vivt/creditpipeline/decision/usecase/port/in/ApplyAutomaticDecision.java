package ru.vivt.creditpipeline.decision.usecase.port.in;

import ru.vivt.creditpipeline.decision.api.model.DecisionResult;

/** Применить кредитную политику к последнему расчёту скоринга и завершить этап решения. */
public interface ApplyAutomaticDecision {

    /**
     * Применяет политику, если заявка в {@code SCORING}, и возвращает текущее состояние.
     * Повтор после коммита возвращает уже принятое решение и не создаёт второй переход.
     */
    DecisionResult apply(long applicationId);
}
