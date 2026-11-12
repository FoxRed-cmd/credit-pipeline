package ru.vivt.creditpipeline.applications.api.event;

/** Пакет документов полон: заявка в {@code SCORING}, пора рассчитать балл и ПДН. */
public record ScoringRequestedEvent(long applicationId) {}
