package ru.vivt.creditpipeline.scoring.api.model;

import java.math.BigDecimal;

/** Четыре группы факторов скорингового балла в нормированном виде 0…1. */
public record ScoringFactors(BigDecimal creditHistory, BigDecimal income, BigDecimal employment, BigDecimal other) {}
