package ru.vivt.creditpipeline.applications.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Срок действия одобрения: 14 дней и проверка «уже истекло» (спека 01 §3). */
class CreditApplicationTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 14, 12, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void approvalExpiresInFourteenDaysAndIsNotExpiredBefore() {
        CreditApplication approved = application(ApplicationStatus.SCORING).withStatus(ApplicationStatus.APPROVED, NOW);

        assertThat(approved.approvalExpiresAt()).isEqualTo(NOW.plusDays(14));
        assertThat(approved.approvalExpired(NOW)).isFalse();
        assertThat(approved.approvalExpired(NOW.plusDays(14).minusSeconds(1))).isFalse();
    }

    @Test
    void approvalIsExpiredAtTheDeadlineAndWithoutDeadline() {
        CreditApplication approved = application(ApplicationStatus.SCORING).withStatus(ApplicationStatus.APPROVED, NOW);
        CreditApplication draft = application(ApplicationStatus.DRAFT);

        assertThat(approved.approvalExpired(NOW.plusDays(14))).isTrue();
        assertThat(draft.approvalExpired(NOW)).isTrue();
    }

    /**
     * Версия строки — инфраструктурная деталь оптимистичной блокировки (ADR 0018 §4):
     * в доменный агрегат она не протекает.
     */
    @Test
    void aggregateHasNoInfrastructureVersion() {
        assertThat(CreditApplication.class.getRecordComponents())
                .extracting(RecordComponent::getName)
                .doesNotContain("version");
    }

    private static CreditApplication application(ApplicationStatus status) {
        return new CreditApplication(
                1L,
                "КЗ-2026-000001",
                10L,
                new BigDecimal("450000.00"),
                36,
                "Ремонт квартиры",
                status,
                null,
                null,
                null,
                null,
                NOW,
                NOW,
                null,
                null,
                null,
                null);
    }
}
