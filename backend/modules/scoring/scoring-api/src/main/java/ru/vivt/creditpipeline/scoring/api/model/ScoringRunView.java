package ru.vivt.creditpipeline.scoring.api.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Один сохранённый расчёт скоринга: итог, факторы и снимок ответа БКИ. */
public record ScoringRunView(
        long id,
        long applicationId,
        int score,
        BigDecimal pdn,
        BigDecimal monthlyPayment,
        BigDecimal interestRate,
        ScoringFactors factors,
        boolean currentDelinquency,
        OffsetDateTime createdAt,
        Long createdBy) {}
