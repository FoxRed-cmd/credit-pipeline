package ru.vivt.creditpipeline.scoring.domain.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.function.IntFunction;
import ru.vivt.creditpipeline.scoring.domain.model.BureauReport;
import ru.vivt.creditpipeline.scoring.domain.model.EmploymentType;
import ru.vivt.creditpipeline.scoring.domain.model.IncomeConfirmation;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringFactors;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringProfile;
import ru.vivt.creditpipeline.scoring.domain.model.ScoringResult;

/**
 * Аддитивно-весовая модель скоринга (спека 01 §4–5, ADR 0003).
 *
 * <p>Балл = 1000 · Σ wᵢxᵢ. Группа «доход и ПДН» зависит от платежа по новому кредиту, а
 * ставка — от балла, поэтому ставка, платёж и ПДН ищутся как неподвижная точка: расчёт
 * повторяется, пока ставка и платёж не перестанут меняться. Для продуктовых значений
 * сходимость наступает за 1–2 итерации.
 */
public class ScoringCalculator {

    private static final BigDecimal W_CREDIT_HISTORY = new BigDecimal("0.40");
    private static final BigDecimal W_INCOME = new BigDecimal("0.30");
    private static final BigDecimal W_EMPLOYMENT = new BigDecimal("0.20");
    private static final BigDecimal W_OTHER = new BigDecimal("0.10");

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final MathContext DIVISION = new MathContext(12, RoundingMode.HALF_UP);
    private static final int MAX_RATE_ITERATIONS = 20;

    public ScoringResult calculate(
            ScoringProfile profile, BureauReport bureau, LocalDate asOf, IntFunction<BigDecimal> rateForScore) {
        BigDecimal rate = rateForScore.apply(0);
        BigDecimal payment = monthlyPayment(profile.amount(), profile.termMonths(), rate);
        BigDecimal pdn = debtLoad(profile, bureau, payment);
        int score = score(profile, bureau, asOf, pdn);
        boolean converged = false;

        for (int iteration = 0; iteration < MAX_RATE_ITERATIONS; iteration++) {
            BigDecimal nextRate = rateForScore.apply(score);
            BigDecimal nextPayment = monthlyPayment(profile.amount(), profile.termMonths(), nextRate);
            BigDecimal nextPdn = debtLoad(profile, bureau, nextPayment);
            int nextScore = score(profile, bureau, asOf, nextPdn);
            boolean stable = nextRate.compareTo(rate) == 0 && nextPayment.compareTo(payment) == 0;
            rate = nextRate;
            payment = nextPayment;
            pdn = nextPdn;
            score = nextScore;
            if (stable) {
                converged = true;
                break;
            }
        }
        if (!converged) {
            throw new IllegalStateException("Ставка и платёж не сошлись за %d итераций: заявка %s"
                    .formatted(MAX_RATE_ITERATIONS, profile.amount()));
        }

        return new ScoringResult(score, pdn, payment, rate, factors(profile, bureau, asOf, pdn));
    }

    /** Аннуитет: P = S · r / (1 − (1 + r)^(−n)), r — месячная ставка. */
    public BigDecimal monthlyPayment(BigDecimal amount, int termMonths, BigDecimal annualRate) {
        BigDecimal monthlyRate = annualRate.divide(BigDecimal.valueOf(1200), DIVISION);
        if (monthlyRate.signum() == 0) {
            return amount.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_UP);
        }
        BigDecimal growth = BigDecimal.ONE.add(monthlyRate).pow(termMonths);
        BigDecimal denominator = BigDecimal.ONE.subtract(BigDecimal.ONE.divide(growth, DIVISION));
        return amount.multiply(monthlyRate).divide(denominator, 2, RoundingMode.HALF_UP);
    }

    /**
     * ПДН = (платежи по действующим кредитам + новый платёж) / доход · 100.
     * Источник платежей — БКИ; поле анкеты используется только как резерв.
     */
    public BigDecimal debtLoad(ScoringProfile profile, BureauReport bureau, BigDecimal newPayment) {
        BigDecimal existing =
                bureau.hasMonthlyPayments() ? bureau.existingMonthlyPayments() : profile.existingMonthlyPayments();
        BigDecimal pdn =
                existing.add(newPayment).multiply(HUNDRED).divide(profile.monthlyIncome(), 2, RoundingMode.HALF_UP);
        return pdn.min(BigDecimal.valueOf(100).setScale(2));
    }

    private int score(ScoringProfile profile, BureauReport bureau, LocalDate asOf, BigDecimal pdn) {
        ScoringFactors factors = factors(profile, bureau, asOf, pdn);
        BigDecimal weighted = factors.creditHistory()
                .multiply(W_CREDIT_HISTORY)
                .add(factors.income().multiply(W_INCOME))
                .add(factors.employment().multiply(W_EMPLOYMENT))
                .add(factors.other().multiply(W_OTHER));
        int score = weighted.multiply(BigDecimal.valueOf(1000))
                .setScale(0, RoundingMode.HALF_UP)
                .intValue();
        return Math.max(0, Math.min(1000, score));
    }

    private ScoringFactors factors(ScoringProfile profile, BureauReport bureau, LocalDate asOf, BigDecimal pdn) {
        BigDecimal creditHistory = average(overdueFactor(bureau), activeLoansFactor(bureau), inquiriesFactor(bureau));
        BigDecimal income = average(pdnFactor(pdn), incomeConfirmationFactor(profile.incomeConfirmation()));
        BigDecimal employment = average(
                employmentTypeFactor(profile.employmentType()),
                tenureFactor(profile.employmentStartDate(), profile.employmentType(), asOf));
        BigDecimal other = average(
                ageFactor(profile.birthDate(), asOf),
                amountToIncomeFactor(profile.amount(), profile.monthlyIncome()),
                termFactor(profile.termMonths()));
        return new ScoringFactors(creditHistory, income, employment, other);
    }

    private static BigDecimal overdueFactor(BureauReport bureau) {
        if (bureau.currentDelinquency()) {
            return value("0.000");
        }
        if (bureau.overdueCount24Months() == 0) {
            return value("1.000");
        }
        if (bureau.overdueCount24Months() <= 2 && bureau.maxOverdueDays24Months() <= 30) {
            return value("0.700");
        }
        return value("0.300");
    }

    private static BigDecimal activeLoansFactor(BureauReport bureau) {
        int loans = bureau.activeLoans();
        if (loans == 0) {
            return value("1.000");
        }
        if (loans <= 2) {
            return value("0.800");
        }
        if (loans <= 4) {
            return value("0.500");
        }
        return value("0.200");
    }

    private static BigDecimal inquiriesFactor(BureauReport bureau) {
        int inquiries = bureau.inquiries6Months();
        if (inquiries <= 1) {
            return value("1.000");
        }
        if (inquiries <= 3) {
            return value("0.700");
        }
        if (inquiries <= 6) {
            return value("0.400");
        }
        return value("0.100");
    }

    private static BigDecimal pdnFactor(BigDecimal pdn) {
        if (pdn.compareTo(BigDecimal.valueOf(30)) <= 0) {
            return value("1.000");
        }
        if (pdn.compareTo(BigDecimal.valueOf(40)) <= 0) {
            return value("0.750");
        }
        if (pdn.compareTo(BigDecimal.valueOf(50)) <= 0) {
            return value("0.450");
        }
        if (pdn.compareTo(BigDecimal.valueOf(65)) <= 0) {
            return value("0.200");
        }
        return value("0.000");
    }

    private static BigDecimal incomeConfirmationFactor(IncomeConfirmation confirmation) {
        return switch (confirmation) {
            case CERTIFICATE -> value("1.000");
            case BANK_STATEMENT -> value("0.700");
            case DECLARED -> value("0.400");
        };
    }

    private static BigDecimal employmentTypeFactor(EmploymentType type) {
        return switch (type) {
            case PERMANENT -> value("1.000");
            case FIXED_TERM -> value("0.700");
            case SELF_EMPLOYED -> value("0.600");
            case UNEMPLOYED -> value("0.000");
        };
    }

    private static BigDecimal tenureFactor(LocalDate start, EmploymentType type, LocalDate asOf) {
        if (type == EmploymentType.UNEMPLOYED || start == null) {
            return value("0.200");
        }
        long months = ChronoUnit.MONTHS.between(start, asOf);
        if (months >= 36) {
            return value("1.000");
        }
        if (months >= 12) {
            return value("0.800");
        }
        if (months >= 6) {
            return value("0.500");
        }
        return value("0.200");
    }

    private static BigDecimal ageFactor(LocalDate birthDate, LocalDate asOf) {
        int age = Period.between(birthDate, asOf).getYears();
        if (age >= 25 && age <= 55) {
            return value("1.000");
        }
        if ((age >= 21 && age <= 24) || (age >= 56 && age <= 65)) {
            return value("0.700");
        }
        return value("0.200");
    }

    private static BigDecimal amountToIncomeFactor(BigDecimal amount, BigDecimal monthlyIncome) {
        BigDecimal ratio = amount.divide(monthlyIncome.multiply(BigDecimal.valueOf(12)), 4, RoundingMode.HALF_UP);
        if (ratio.compareTo(BigDecimal.ONE) <= 0) {
            return value("1.000");
        }
        if (ratio.compareTo(BigDecimal.valueOf(2)) <= 0) {
            return value("0.700");
        }
        if (ratio.compareTo(BigDecimal.valueOf(3)) <= 0) {
            return value("0.400");
        }
        return value("0.100");
    }

    private static BigDecimal termFactor(int termMonths) {
        if (termMonths <= 36) {
            return value("1.000");
        }
        if (termMonths <= 60) {
            return value("0.700");
        }
        return value("0.400");
    }

    private static BigDecimal average(BigDecimal... values) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal value : values) {
            sum = sum.add(value);
        }
        return sum.divide(BigDecimal.valueOf(values.length), 3, RoundingMode.HALF_UP);
    }

    private static BigDecimal value(String value) {
        return new BigDecimal(value);
    }
}
