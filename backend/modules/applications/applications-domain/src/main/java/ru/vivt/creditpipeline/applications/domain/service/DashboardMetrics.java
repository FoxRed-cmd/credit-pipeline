package ru.vivt.creditpipeline.applications.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DashboardSummary;
import ru.vivt.creditpipeline.applications.domain.model.DashboardTotals;
import ru.vivt.creditpipeline.applications.domain.model.DashboardWeek;

/**
 * Формулы дашборда (спека 04 §3.7): конверсия «подано → выдано», доля автоматических
 * решений и среднее время автопрохождения. Домен не знает, откуда пришли счётчики, поэтому
 * формулы проверяются без базы и веб-слоя.
 */
public final class DashboardMetrics {

    private DashboardMetrics() {}

    public static DashboardSummary summarise(
            Map<ApplicationStatus, Long> byStatus,
            BigDecimal approvedSum,
            DashboardTotals totals,
            List<LocalDate> weeks,
            List<DashboardWeek> buckets) {
        Map<LocalDate, DashboardWeek> byWeek = new LinkedHashMap<>();
        for (DashboardWeek bucket : buckets) {
            byWeek.merge(bucket.periodStart(), bucket, DashboardWeek::addCounts);
        }
        List<DashboardWeek> series = weeks.stream()
                .map(week -> byWeek.getOrDefault(week, new DashboardWeek(week, 0, 0, 0, 0)))
                .toList();

        long decisions = totals.autoDecisions() + totals.manualDecisions();
        return new DashboardSummary(
                byStatus,
                approvedSum,
                average(totals.scoreSum(), totals.scoredCount()),
                percentage(totals.issuedCount(), totals.submittedCount()),
                percentage(totals.autoDecisions(), decisions),
                autoProcessingHours(totals),
                series);
    }

    private static double average(BigDecimal sum, long count) {
        return count == 0 ? 0 : round(sum.doubleValue() / count);
    }

    private static double percentage(long part, long total) {
        return total == 0 ? 0 : round(part * 100.0 / total);
    }

    private static double autoProcessingHours(DashboardTotals totals) {
        if (totals.autoProcessingSamples() == 0) {
            return 0;
        }
        return round(totals.autoProcessingSeconds().doubleValue() / totals.autoProcessingSamples() / 3600.0);
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
