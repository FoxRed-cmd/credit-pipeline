package ru.vivt.creditpipeline.scoring.api.port;

/**
 * Запись рекомендации кредитной политики к сохранённому расчёту. Рекомендация — не часть
 * расчёта: её выносит модуль решений, а карточка специалиста читает вместе со скорингом.
 */
public interface ScoringOutcomeRecorder {

    void record(long scoringRunId, String recommendation, String reason);
}
