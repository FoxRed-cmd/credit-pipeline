package ru.vivt.creditpipeline.applications.api.model;

import java.math.BigDecimal;

/** Условия и статус заявки без доменного enum: снимок для соседних модулей. */
public record ApplicationFacts(long id, long clientId, BigDecimal amount, int termMonths, String status) {}
