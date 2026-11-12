package ru.vivt.creditpipeline.decision.usecase.port.in;

/** Применить кредитную политику к последнему расчёту скоринга и завершить этап решения. */
public interface ApplyAutomaticDecision {

    void apply(long applicationId);
}
