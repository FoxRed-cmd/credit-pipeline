package ru.vivt.creditpipeline.clients.api.port;

import java.time.OffsetDateTime;

/**
 * Отметка проверки набора документов клиента. Её ставит специалист при любом ручном решении —
 * и при одобрении, и при отказе (ADR 0024): «проверено» значит, что человек посмотрел документы.
 * Актуальность отметки — отдельный расчёт (проверено, не менялось, не старше 12 месяцев).
 */
public interface ClientDocumentVerification {

    void markVerified(long clientId, OffsetDateTime verifiedAt);
}
