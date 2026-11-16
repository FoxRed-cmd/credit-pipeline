package ru.vivt.creditpipeline.applications.api.port;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.model.BorrowerProfileView;

/**
 * Данные заявки для соседних шагов конвейера: проверки пакета, скоринга и решения. Все
 * методы вызываются в транзакции конвейера, начатой модулем заявок.
 */
public interface ApplicationScoringView {

    Optional<ApplicationFacts> findById(long applicationId);

    Optional<BorrowerProfileView> findBorrowerProfile(long applicationId);

    /**
     * Известный клиент — есть хотя бы одна выданная или одобренная заявка после
     * {@code notBefore} (спека 01 §3.2, ADR 0025). Одобрение учитывается и тогда, когда
     * клиент потом отказался или срок оферты истёк; кредитные отказы банка статус
     * известного клиента не снимают.
     */
    boolean isKnownClient(long clientId, OffsetDateTime notBefore);

    /** Обновляет {@code current_score/current_pdn/current_rate/monthly_payment} заявки. */
    void recordScoring(
            long applicationId,
            int score,
            BigDecimal pdn,
            BigDecimal interestRate,
            BigDecimal monthlyPayment,
            OffsetDateTime calculatedAt);
}
