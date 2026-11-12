package ru.vivt.creditpipeline.scoring.domain.model;

import java.math.BigDecimal;

/**
 * Ответ бюро кредитных историй. {@code existingMonthlyPayments} пуст, если БКИ не вернуло
 * сумму действующих платежей: тогда ПДН считает резервное поле анкеты (спека 01 §5).
 */
public record BureauReport(
        int overdueCount24Months,
        int maxOverdueDays24Months,
        boolean currentDelinquency,
        int activeLoans,
        int inquiries6Months,
        BigDecimal existingMonthlyPayments) {

    public boolean hasMonthlyPayments() {
        return existingMonthlyPayments != null;
    }
}
