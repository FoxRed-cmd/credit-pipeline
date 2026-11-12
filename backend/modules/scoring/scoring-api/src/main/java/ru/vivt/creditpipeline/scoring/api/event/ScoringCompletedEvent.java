package ru.vivt.creditpipeline.scoring.api.event;

/** Расчёт скоринга сохранён; кредитная политика может вынести решение по заявке. */
public record ScoringCompletedEvent(long applicationId) {}
