package ru.vivt.creditpipeline.scoring.api.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Один сохранённый расчёт скоринга: итог, факторы, снимок ответа БКИ и рекомендация
 * кредитной политики. Рекомендацию записывает модуль решений сразу после расчёта;
 * {@code recommendation} и {@code recommendationReason} пусты, пока правила не применены.
 */
public record ScoringRunView(
        long id,
        long applicationId,
        int score,
        BigDecimal pdn,
        BigDecimal monthlyPayment,
        BigDecimal interestRate,
        ScoringFactors factors,
        boolean currentDelinquency,
        String recommendation,
        String recommendationReason,
        OffsetDateTime createdAt,
        Long createdBy) {}
