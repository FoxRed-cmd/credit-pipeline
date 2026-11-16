package ru.vivt.creditpipeline.clients.domain.service;

import java.time.OffsetDateTime;

/**
 * Правило актуальности документов (ADR 0024): набор считается актуальным, если специалист его
 * проверил, после проверки он не менялся и проверка не старше 12 месяцев. Только по такому
 * набору возможно автоодобрение.
 *
 * <p>Класс без Spring: домен остаётся чистым, время передаётся аргументом.
 */
public final class DocumentSetCurrency {

    /** Срок, после которого проверка документов считается устаревшей. */
    public static final int VALID_MONTHS = 12;

    private DocumentSetCurrency() {}

    public static boolean isCurrent(OffsetDateTime verifiedAt, OffsetDateTime changedAt, OffsetDateTime now) {
        if (verifiedAt == null) {
            return false;
        }
        if (changedAt != null && changedAt.isAfter(verifiedAt)) {
            return false;
        }
        return !verifiedAt.isBefore(now.minusMonths(VALID_MONTHS));
    }
}
