package ru.vivt.creditpipeline.scoring.domain.model;

import java.math.BigDecimal;

/** Итог одного расчёта: балл, ПДН, платёж, ставка и раскладка факторов. */
public record ScoringResult(
        int score, BigDecimal pdn, BigDecimal monthlyPayment, BigDecimal interestRate, ScoringFactors factors) {}
