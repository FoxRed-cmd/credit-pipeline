package ru.vivt.creditpipeline.applications.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DashboardSummary;
import ru.vivt.creditpipeline.applications.domain.model.DashboardTotals;
import ru.vivt.creditpipeline.applications.domain.model.DashboardWeek;

class DashboardMetricsTest {

    private static final LocalDate FIRST_WEEK = LocalDate.of(2026, 10, 19);
    private static final LocalDate SECOND_WEEK = LocalDate.of(2026, 10, 26);

    @Test
    void derivesKpisFromTotalsAndApprovedVolume() {
        DashboardTotals totals = new DashboardTotals(new BigDecimal("1400"), 2, 4, 1, 3, 1, new BigDecimal("7200"), 2);

        DashboardSummary summary = DashboardMetrics.summarise(
                statuses(Map.of(ApplicationStatus.APPROVED, 2L, ApplicationStatus.ISSUED, 1L)),
                new BigDecimal("1250000.00"),
                totals,
                List.of(FIRST_WEEK, SECOND_WEEK),
                List.of());

        assertThat(summary.approvedSum()).isEqualByComparingTo("1250000.00");
        assertThat(summary.averageScore()).isEqualTo(700.0);
        assertThat(summary.conversionRate()).isEqualTo(25.0);
        assertThat(summary.stpShare()).isEqualTo(75.0);
        assertThat(summary.averageAutoProcessingHours()).isEqualTo(1.0);
    }

    @Test
    void fillsWeeksWithoutEventsWithZerosAndKeepsEventWeeks() {
        DashboardWeek second = new DashboardWeek(SECOND_WEEK, 3, 2, 1, 1);

        DashboardSummary summary = DashboardMetrics.summarise(
                statuses(Map.of()), BigDecimal.ZERO, emptyTotals(), List.of(FIRST_WEEK, SECOND_WEEK), List.of(second));

        assertThat(summary.series()).containsExactly(new DashboardWeek(FIRST_WEEK, 0, 0, 0, 0), second);
    }

    @Test
    void sumsRowsThatFallIntoTheSameWeek() {
        DashboardSummary summary = DashboardMetrics.summarise(
                statuses(Map.of()),
                BigDecimal.ZERO,
                emptyTotals(),
                List.of(FIRST_WEEK),
                List.of(new DashboardWeek(FIRST_WEEK, 1, 0, 1, 0), new DashboardWeek(FIRST_WEEK, 2, 1, 0, 1)));

        assertThat(summary.series()).containsExactly(new DashboardWeek(FIRST_WEEK, 3, 1, 1, 1));
    }

    @Test
    void zeroDenominatorsProduceZeroRatesInsteadOfDivisionByZero() {
        DashboardSummary summary = DashboardMetrics.summarise(
                statuses(Map.of()), BigDecimal.ZERO, emptyTotals(), List.of(FIRST_WEEK), List.of());

        assertThat(summary.averageScore()).isZero();
        assertThat(summary.conversionRate()).isZero();
        assertThat(summary.stpShare()).isZero();
        assertThat(summary.averageAutoProcessingHours()).isZero();
    }

    @Test
    void keepsTerminalStatusesEvenWhenTheCountIsZero() {
        DashboardSummary summary = DashboardMetrics.summarise(
                statuses(Map.of(ApplicationStatus.CANCELLED, 2L)),
                BigDecimal.ZERO,
                emptyTotals(),
                List.of(),
                List.of());

        assertThat(summary.byStatus()).containsEntry(ApplicationStatus.CANCELLED, 2L);
        assertThat(summary.byStatus()).containsEntry(ApplicationStatus.EXPIRED, 0L);
        assertThat(summary.byStatus()).hasSize(ApplicationStatus.values().length);
    }

    private static DashboardTotals emptyTotals() {
        return new DashboardTotals(BigDecimal.ZERO, 0, 0, 0, 0, 0, BigDecimal.ZERO, 0);
    }

    private static Map<ApplicationStatus, Long> statuses(Map<ApplicationStatus, Long> counts) {
        Map<ApplicationStatus, Long> all = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            all.put(status, counts.getOrDefault(status, 0L));
        }
        return all;
    }
}
