package ru.vivt.creditpipeline.scoring.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Сохранённый расчёт. {@code bureauSummary} — снимок ответа БКИ в виде JSON-совместимой
 * карты; {@code createdBy} пуст у системного расчёта.
 */
public record ScoringRun(
        Long id,
        long applicationId,
        int score,
        BigDecimal pdn,
        BigDecimal monthlyPayment,
        ScoringFactors factors,
        Map<String, Object> bureauSummary,
        String modelVersion,
        Long createdBy,
        OffsetDateTime createdAt) {}
