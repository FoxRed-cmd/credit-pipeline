package ru.vivt.creditpipeline.decision.api.port;

import java.math.BigDecimal;

/**
 * Справочник ставок по скоринговому диапазону (спека 01 §5). Реализуется модулем
 * решений; скоринг использует его для расчёта платежа и ПДН.
 */
public interface InterestRateTable {

    BigDecimal rateFor(int score);
}
