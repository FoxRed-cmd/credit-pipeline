package ru.vivt.creditpipeline.decision.domain.model;

/** Рекомендация правил и её обоснование для истории и экрана специалиста. */
public record PolicyDecision(Recommendation recommendation, String reason) {}
