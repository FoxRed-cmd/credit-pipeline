package ru.vivt.creditpipeline.core.application.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Приводит денежные значения из команды (double) к масштабу БД. */
final class Money {

    static BigDecimal of(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private Money() {}
}
