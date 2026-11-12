package ru.vivt.creditpipeline.scoring.adapter.bureau;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.scoring.domain.model.BureauReport;
import ru.vivt.creditpipeline.scoring.usecase.port.out.CreditBureauClient;

/**
 * Детерминированный мок БКИ для демонстрационного сценария: один действующий кредит,
 * без просрочек и запросов, платёж 10 000 ₽. Реальный БКИ вынесен за границу курсовой.
 */
@Component
public class MockCreditBureauClient implements CreditBureauClient {

    private static final BureauReport FIXED_REPORT = new BureauReport(0, 0, false, 1, 1, new BigDecimal("10000.00"));

    @Override
    public BureauReport fetch(long clientId) {
        return FIXED_REPORT;
    }
}
