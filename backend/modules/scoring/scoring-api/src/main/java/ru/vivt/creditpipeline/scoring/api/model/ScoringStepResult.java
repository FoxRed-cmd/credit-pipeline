package ru.vivt.creditpipeline.scoring.api.model;

/**
 * Состояние шага скоринга. Активность возвращает его, чтобы повтор после коммита не был
 * неотличим от первого выполнения (ADR 0018).
 */
public enum ScoringStepResult {
    /** Расчёт выполнен и сохранён. */
    CALCULATED,

    /** Расчёт уже закоммичен ранее: повтор активности не создаёт вторую строку. */
    ALREADY_CALCULATED,

    /** Заявка уже не в {@code SCORING}: шаг неприменим, состояние читается из базы. */
    NOT_APPLICABLE
}
