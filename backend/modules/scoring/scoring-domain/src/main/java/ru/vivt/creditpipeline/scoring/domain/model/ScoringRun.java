package ru.vivt.creditpipeline.scoring.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Сохранённый расчёт. {@code bureauSummary} — снимок ответа БКИ в виде JSON-совместимой
 * карты; {@code recommendation} и {@code recommendationReason} заполняет модуль решений
 * после применения кредитной политики; {@code createdBy} пуст у системного расчёта.
 */
public record ScoringRun(
        Long id,
        long applicationId,
        int score,
        BigDecimal pdn,
        BigDecimal monthlyPayment,
        ScoringFactors factors,
        Map<String, Object> bureauSummary,
        String recommendation,
        String recommendationReason,
        String modelVersion,
        Long createdBy,
        OffsetDateTime createdAt) {}
