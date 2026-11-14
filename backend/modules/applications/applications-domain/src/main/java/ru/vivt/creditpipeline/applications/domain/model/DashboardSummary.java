package ru.vivt.creditpipeline.applications.domain.model;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Сводка по конвейеру для дашборда руководителя: текущее распределение по статусам,
 * объём одобренных кредитов и метрики STP. Ряд подано/выдано разложен по неделям.
 */
public record DashboardSummary(
        Map<ApplicationStatus, Long> byStatus,
        BigDecimal approvedSum,
        double averageScore,
        double conversionRate,
        double stpShare,
        double averageAutoProcessingHours,
        List<DashboardWeek> series) {

    public DashboardSummary {
        EnumMap<ApplicationStatus, Long> statuses = new EnumMap<>(ApplicationStatus.class);
        statuses.putAll(byStatus);
        byStatus = Collections.unmodifiableMap(statuses);
        series = List.copyOf(series);
    }
}
