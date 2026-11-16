package ru.vivt.creditpipeline.clients.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/**
 * Актуальные документы (ADR 0024): набор проверен, не менялся после проверки и проверка
 * не старше 12 месяцев. Только по такому набору возможно автоодобрение.
 */
class DocumentSetCurrencyTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-16T12:00:00Z");

    @Test
    void neverVerifiedSetIsNotCurrent() {
        assertThat(DocumentSetCurrency.isCurrent(null, null, NOW)).isFalse();
        assertThat(DocumentSetCurrency.isCurrent(null, NOW.minusDays(1), NOW)).isFalse();
    }

    @Test
    void verifiedSetWithoutChangesIsCurrent() {
        assertThat(DocumentSetCurrency.isCurrent(NOW.minusDays(10), null, NOW)).isTrue();
    }

    @Test
    void changeAfterVerificationMakesSetNotCurrent() {
        assertThat(DocumentSetCurrency.isCurrent(NOW.minusDays(10), NOW.minusDays(1), NOW))
                .isFalse();
    }

    @Test
    void changeBeforeVerificationStillCountsAsVerified() {
        assertThat(DocumentSetCurrency.isCurrent(NOW.minusDays(1), NOW.minusDays(10), NOW))
                .isTrue();
    }

    @Test
    void verificationOlderThanTwelveMonthsIsNotCurrent() {
        assertThat(DocumentSetCurrency.isCurrent(NOW.minusMonths(12).minusDays(1), null, NOW))
                .isFalse();
        assertThat(DocumentSetCurrency.isCurrent(NOW.minusMonths(12).plusDays(1), null, NOW))
                .isTrue();
    }
}
