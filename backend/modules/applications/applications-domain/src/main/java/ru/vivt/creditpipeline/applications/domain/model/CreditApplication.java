package ru.vivt.creditpipeline.applications.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Агрегат заявки: условия, идентификатор клиента и текущий статус. Клиент принадлежит
 * соседнему модулю, поэтому хранится только {@code clientId}.
 */
public record CreditApplication(
        Long id,
        String number,
        Long clientId,
        BigDecimal amount,
        Integer termMonths,
        String purpose,
        ApplicationStatus status,
        Integer currentScore,
        BigDecimal currentPdn,
        BigDecimal currentRate,
        BigDecimal monthlyPayment,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime submittedAt,
        OffsetDateTime decidedAt,
        OffsetDateTime approvalExpiresAt,
        DecisionMode decisionMode) {

    private static final int APPROVAL_VALID_DAYS = 14;

    /** Условия меняются только в черновике; проверка статуса — в прикладном слое. */
    public CreditApplication withTerms(
            BigDecimal newAmount, Integer newTermMonths, String newPurpose, OffsetDateTime now) {
        return new CreditApplication(
                id,
                number,
                clientId,
                newAmount,
                newTermMonths,
                newPurpose,
                status,
                currentScore,
                currentPdn,
                currentRate,
                monthlyPayment,
                createdAt,
                now,
                submittedAt,
                decidedAt,
                approvalExpiresAt,
                decisionMode);
    }

    /** Новый статус выставляет прикладной слой после проверки таблицы переходов. */
    public CreditApplication withStatus(ApplicationStatus target, OffsetDateTime now) {
        OffsetDateTime newSubmittedAt = target == ApplicationStatus.SUBMITTED ? now : submittedAt;
        OffsetDateTime newDecidedAt =
                target == ApplicationStatus.APPROVED || target == ApplicationStatus.REJECTED ? now : decidedAt;
        OffsetDateTime newApprovalExpiresAt =
                target == ApplicationStatus.APPROVED ? now.plusDays(APPROVAL_VALID_DAYS) : approvalExpiresAt;
        return new CreditApplication(
                id,
                number,
                clientId,
                amount,
                termMonths,
                purpose,
                target,
                currentScore,
                currentPdn,
                currentRate,
                monthlyPayment,
                createdAt,
                now,
                newSubmittedAt,
                newDecidedAt,
                newApprovalExpiresAt,
                decisionMode);
    }

    /** Срок действия одобрения не задан или уже прошёл. */
    public boolean approvalExpired(OffsetDateTime at) {
        return approvalExpiresAt == null || !approvalExpiresAt.isAfter(at);
    }

    /** Снимок последнего расчёта; полная история хранится в {@code scoring.scoring_runs}. */
    public CreditApplication withScoring(
            int score, BigDecimal pdn, BigDecimal rate, BigDecimal payment, OffsetDateTime now) {
        return new CreditApplication(
                id,
                number,
                clientId,
                amount,
                termMonths,
                purpose,
                status,
                score,
                pdn,
                rate,
                payment,
                createdAt,
                now,
                submittedAt,
                decidedAt,
                approvalExpiresAt,
                decisionMode);
    }

    /** Снимок способа принятия решения: реестр фильтрует по нему без схемы решений. */
    public CreditApplication withDecisionMode(DecisionMode mode, OffsetDateTime now) {
        return new CreditApplication(
                id,
                number,
                clientId,
                amount,
                termMonths,
                purpose,
                status,
                currentScore,
                currentPdn,
                currentRate,
                monthlyPayment,
                createdAt,
                now,
                submittedAt,
                decidedAt,
                approvalExpiresAt,
                mode);
    }
}
