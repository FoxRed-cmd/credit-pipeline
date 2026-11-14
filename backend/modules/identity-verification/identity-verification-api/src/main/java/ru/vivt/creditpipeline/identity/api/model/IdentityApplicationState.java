package ru.vivt.creditpipeline.identity.api.model;

import java.time.OffsetDateTime;

/**
 * Состояние заявки, нужное подтверждению личности: владелец, статус и срок одобрения.
 * Домен заявок остаётся закрытым для модуля identity.
 */
public record IdentityApplicationState(
        long applicationId, long clientId, String status, OffsetDateTime approvalExpiresAt) {

    public boolean approved() {
        return "APPROVED".equals(status);
    }

    public boolean offerExpired(OffsetDateTime now) {
        return approvalExpiresAt == null || !approvalExpiresAt.isAfter(now);
    }
}
