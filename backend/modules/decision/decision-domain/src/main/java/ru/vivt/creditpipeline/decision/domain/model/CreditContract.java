package ru.vivt.creditpipeline.decision.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Кредитный договор, сформированный из одобренного решения. Договор хранится без графика:
 * платёж и график детерминированно вычисляются из суммы, срока и ставки (спека 02 §2.9).
 */
public record CreditContract(
        Long id,
        long applicationId,
        long decisionId,
        String number,
        BigDecimal amount,
        int termMonths,
        BigDecimal interestRate,
        BigDecimal monthlyPayment,
        LocalDate firstPaymentDate,
        OffsetDateTime createdAt,
        OffsetDateTime signedAt) {

    /** Подпись фиксируется один раз: повторная не сдвигает {@code signedAt}. */
    public CreditContract withSignature(OffsetDateTime signed) {
        return signedAt != null
                ? this
                : new CreditContract(
                        id,
                        applicationId,
                        decisionId,
                        number,
                        amount,
                        termMonths,
                        interestRate,
                        monthlyPayment,
                        firstPaymentDate,
                        createdAt,
                        signed);
    }
}
