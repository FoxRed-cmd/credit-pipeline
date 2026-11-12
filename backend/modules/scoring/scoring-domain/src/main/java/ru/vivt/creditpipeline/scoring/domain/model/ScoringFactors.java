package ru.vivt.creditpipeline.scoring.domain.model;

import java.math.BigDecimal;

/** Нормированные значения четырёх групп факторов (0…1). */
public record ScoringFactors(BigDecimal creditHistory, BigDecimal income, BigDecimal employment, BigDecimal other) {}
