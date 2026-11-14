package ru.vivt.creditpipeline.decision.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Аннуитет и график платежей спеки 01 §5: платёж, сумма основного долга и даты. */
class AnnuityScheduleTest {

    @Test
    void monthlyPaymentMatchesTheAnnuityFormula() {
        BigDecimal payment = AnnuitySchedule.monthlyPayment(new BigDecimal("100000.00"), 12, new BigDecimal("12.00"));

        assertThat(payment).isEqualByComparingTo("8884.88");
    }

    @Test
    void scheduleRepaysPrincipalExactlyAndUsesMonthlyDates() {
        LocalDate firstPayment = LocalDate.of(2026, 12, 24);

        List<AnnuitySchedule.Installment> schedule =
                AnnuitySchedule.installments(new BigDecimal("450000.00"), 36, new BigDecimal("18.50"), firstPayment);

        assertThat(schedule).hasSize(36);
        assertThat(schedule.getFirst().date()).isEqualTo(firstPayment);
        assertThat(schedule.get(1).date()).isEqualTo(firstPayment.plusMonths(1));
        assertThat(schedule.getLast().date()).isEqualTo(firstPayment.plusMonths(35));
        assertThat(schedule.stream()
                        .map(AnnuitySchedule.Installment::principal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("450000.00");
        assertThat(schedule.getLast().remaining()).isEqualByComparingTo("0.00");
        assertThat(schedule.getFirst().payment())
                .isEqualByComparingTo(
                        AnnuitySchedule.monthlyPayment(new BigDecimal("450000.00"), 36, new BigDecimal("18.50")));
    }

    @Test
    void everyPaymentIsTheMonthlyAnnuityExceptTheLastRoundingResidual() {
        BigDecimal payment = AnnuitySchedule.monthlyPayment(new BigDecimal("450000.00"), 36, new BigDecimal("18.50"));

        List<AnnuitySchedule.Installment> schedule = AnnuitySchedule.installments(
                new BigDecimal("450000.00"), 36, new BigDecimal("18.50"), LocalDate.of(2026, 12, 24));

        assertThat(schedule.subList(0, 35))
                .allSatisfy(installment -> assertThat(installment.payment()).isEqualByComparingTo(payment));
        assertThat(schedule.getLast().payment()).isPositive();
    }
}
