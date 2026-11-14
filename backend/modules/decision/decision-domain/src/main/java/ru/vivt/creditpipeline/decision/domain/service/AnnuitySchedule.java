package ru.vivt.creditpipeline.decision.domain.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Аннуитетный платёж и график погашения (спека 01 §5). График не хранится: он
 * детерминированно вычисляется из суммы, срока и ставки, поэтому PDF и тесты не зависят
 * от времени подписания.
 */
public final class AnnuitySchedule {

    private static final MathContext DIVISION = new MathContext(20, RoundingMode.HALF_UP);
    private static final int MONEY_SCALE = 2;
    private static final BigDecimal MONTHS_IN_YEAR = BigDecimal.valueOf(12);
    private static final BigDecimal PERCENT = BigDecimal.valueOf(100);

    /** P = S · r / (1 − (1 + r)^(−n)), r — месячная ставка. */
    public static BigDecimal monthlyPayment(BigDecimal amount, int termMonths, BigDecimal annualRate) {
        if (amount.signum() <= 0 || termMonths <= 0) {
            throw new IllegalArgumentException("Сумма и срок кредита должны быть положительными");
        }
        BigDecimal monthlyRate = annualRate.divide(MONTHS_IN_YEAR.multiply(PERCENT), DIVISION);
        if (monthlyRate.signum() == 0) {
            return amount.divide(BigDecimal.valueOf(termMonths), MONEY_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal growth = BigDecimal.ONE.add(monthlyRate).pow(termMonths);
        BigDecimal denominator = BigDecimal.ONE.subtract(BigDecimal.ONE.divide(growth, DIVISION));
        return amount.multiply(monthlyRate).divide(denominator, MONEY_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * График из {@code termMonths} платежей: проценты начисляются на остаток, последний
     * платёж закрывает остаток основного долга, поэтому сумма графика сходится с договором.
     */
    public static List<Installment> installments(
            BigDecimal amount, int termMonths, BigDecimal annualRate, LocalDate firstPaymentDate) {
        BigDecimal monthlyRate = annualRate.divide(MONTHS_IN_YEAR.multiply(PERCENT), DIVISION);
        BigDecimal payment = monthlyPayment(amount, termMonths, annualRate);
        List<Installment> schedule = new ArrayList<>(termMonths);
        BigDecimal remaining = amount.setScale(MONEY_SCALE, RoundingMode.HALF_UP);

        for (int number = 1; number <= termMonths; number++) {
            LocalDate date = firstPaymentDate.plusMonths(number - 1L);
            BigDecimal interest = remaining.multiply(monthlyRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal principal = payment.subtract(interest);
            boolean last = number == termMonths;
            if (last || principal.compareTo(remaining) >= 0) {
                principal = remaining;
            }
            BigDecimal installmentPayment = principal.add(interest).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            remaining = remaining.subtract(principal);
            schedule.add(new Installment(number, date, installmentPayment, principal, interest, remaining));
        }
        return List.copyOf(schedule);
    }

    /** Строка графика: платёж, его разложение на долг и проценты и остаток после платежа. */
    public record Installment(
            int number,
            LocalDate date,
            BigDecimal payment,
            BigDecimal principal,
            BigDecimal interest,
            BigDecimal remaining) {}

    private AnnuitySchedule() {}
}
