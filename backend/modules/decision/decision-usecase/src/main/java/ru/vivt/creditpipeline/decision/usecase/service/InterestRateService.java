package ru.vivt.creditpipeline.decision.usecase.service;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.decision.api.port.InterestRateTable;
import ru.vivt.creditpipeline.decision.usecase.port.out.InterestRateRepository;

/** Ставка по баллу; ниже минимального диапазона действует ставка первого диапазона. */
@Service
public class InterestRateService implements InterestRateTable {

    private static final int MIN_SCORE = 350;

    private final InterestRateRepository interestRates;

    public InterestRateService(InterestRateRepository interestRates) {
        this.interestRates = interestRates;
    }

    @Override
    public BigDecimal rateFor(int score) {
        int normalized = Math.max(score, MIN_SCORE);
        return interestRates
                .findRateFor(normalized)
                .orElseThrow(() ->
                        new IllegalStateException("В справочнике interest_rates нет ставки для балла " + normalized));
    }
}
