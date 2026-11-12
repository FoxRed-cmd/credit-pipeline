package ru.vivt.creditpipeline.scoring.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.scoring.domain.model.BureauReport;
import ru.vivt.creditpipeline.scoring.domain.model.EmploymentType;
import ru.vivt.creditpipeline.scoring.domain.model.IncomeConfirmation;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringProfile;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringResult;

/** Формулы спеки 01 §4–5: аннуитет, ПДН и аддитивно-весовой балл. */
class ScoringCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 1, 1);
    private final ScoringCalculator calculator = new ScoringCalculator();

    @Test
    void idealProfileScoresOneThousand() {
        ScoringResult result =
                calculator.calculate(profile("100000", "0"), goodBureau("0"), TODAY, score -> rate("15"));

        assertThat(result.score()).isEqualTo(1000);
        assertThat(result.factors().creditHistory()).isEqualByComparingTo("1.000");
        assertThat(result.factors().income()).isEqualByComparingTo("1.000");
        assertThat(result.factors().employment()).isEqualByComparingTo("1.000");
        assertThat(result.factors().other()).isEqualByComparingTo("1.000");
    }

    @Test
    void annuityMatchesClosedFormFormula() {
        BigDecimal payment = calculator.monthlyPayment(new BigDecimal("100000"), 12, new BigDecimal("12.00"));

        assertThat(payment).isEqualByComparingTo("8884.88");
    }

    @Test
    void debtLoadPrefersBureauPaymentsOverProfileFallback() {
        BigDecimal payment = new BigDecimal("10000");
        ScoringProfile profile = profile("100000", "50000");

        BigDecimal fromBureau = calculator.debtLoad(profile, goodBureau("10000"), payment);
        BigDecimal fromFallback = calculator.debtLoad(profile, goodBureau(null), payment);

        assertThat(fromBureau).isEqualByComparingTo("20.00");
        assertThat(fromFallback).isEqualByComparingTo("60.00");
    }

    @Test
    void currentDelinquencyLowersCreditHistoryFactorAndScore() {
        BureauReport delinquent = new BureauReport(2, 45, true, 0, 0, new BigDecimal("10000"));
        BureauReport clean = new BureauReport(0, 0, false, 0, 0, new BigDecimal("10000"));

        ScoringResult withDelinquency =
                calculator.calculate(profile("100000", "0"), delinquent, TODAY, score -> rate("15"));
        ScoringResult withoutDelinquency =
                calculator.calculate(profile("100000", "0"), clean, TODAY, score -> rate("15"));

        assertThat(withDelinquency.factors().creditHistory()).isEqualByComparingTo("0.667");
        assertThat(withDelinquency.score()).isLessThan(withoutDelinquency.score());
        assertThat(withoutDelinquency.score()).isEqualTo(1000);
    }

    @Test
    void rateIsResolvedFromFinalScoreWithoutChangingIt() {
        ScoringResult result = calculator.calculate(
                profile("100000", "0"), goodBureau("0"), TODAY, score -> rate(score >= 750 ? "15" : "26"));

        assertThat(result.interestRate()).isEqualByComparingTo("15");
        assertThat(result.monthlyPayment())
                .isEqualByComparingTo(calculator.monthlyPayment(new BigDecimal("300000"), 24, new BigDecimal("15")));
        assertThat(result.score()).isEqualTo(1000);
    }

    private static ScoringProfile profile(String income, String existingPayments) {
        return new ScoringProfile(
                new BigDecimal("300000"),
                24,
                new BigDecimal(income),
                IncomeConfirmation.CERTIFICATE,
                EmploymentType.PERMANENT,
                LocalDate.of(2020, 1, 1),
                new BigDecimal(existingPayments),
                LocalDate.of(1990, 1, 1));
    }

    private static BureauReport goodBureau(String existingPayments) {
        return new BureauReport(0, 0, false, 0, 0, existingPayments == null ? null : new BigDecimal(existingPayments));
    }

    private static BigDecimal rate(String value) {
        return new BigDecimal(value);
    }
}
