package ru.vivt.creditpipeline.core.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Агрегат заявки: условия, клиент и текущий статус. */
public record CreditApplication(
        Long id,
        String number,
        Client client,
        BigDecimal amount,
        Integer termMonths,
        String purpose,
        ApplicationStatus status,
        Integer currentScore,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime submittedAt,
        OffsetDateTime decidedAt,
        OffsetDateTime approvalExpiresAt) {

    /** Условия меняются только в черновике; проверка статуса — в прикладном слое. */
    public CreditApplication withTerms(
            BigDecimal newAmount, Integer newTermMonths, String newPurpose, OffsetDateTime now) {
        return new CreditApplication(
                id,
                number,
                client,
                newAmount,
                newTermMonths,
                newPurpose,
                status,
                currentScore,
                createdAt,
                now,
                submittedAt,
                decidedAt,
                approvalExpiresAt);
    }

    /** Новый статус выставляет прикладной слой после проверки таблицы переходов. */
    public CreditApplication withStatus(ApplicationStatus target, OffsetDateTime now) {
        OffsetDateTime newSubmittedAt = target == ApplicationStatus.SUBMITTED ? now : submittedAt;
        OffsetDateTime newDecidedAt =
                target == ApplicationStatus.APPROVED || target == ApplicationStatus.REJECTED ? now : decidedAt;
        return new CreditApplication(
                id,
                number,
                client,
                amount,
                termMonths,
                purpose,
                target,
                currentScore,
                createdAt,
                now,
                newSubmittedAt,
                newDecidedAt,
                approvalExpiresAt);
    }
}
