package ru.vivt.creditpipeline.sharedkernel;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Приводит денежные значения из команды (double) к масштабу БД. */
public final class Money {

    public static BigDecimal of(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private Money() {}
}
