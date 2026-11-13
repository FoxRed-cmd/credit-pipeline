package ru.vivt.creditpipeline.applications.api.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Условия, статус и снимок последнего скоринга заявки без доменного enum: снимок для
 * соседних модулей. {@code currentScore}/{@code updatedAt} позволяют шагу скоринга
 * отличить повтор активности после коммита от нового расчёта.
 */
public record ApplicationFacts(
        long id,
        long clientId,
        BigDecimal amount,
        int termMonths,
        String status,
        Integer currentScore,
        OffsetDateTime updatedAt) {}
