package ru.vivt.creditpipeline.applications.domain.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Точка недельного ряда дашборда. {@code periodStart} — понедельник недели в UTC.
 */
public record DashboardWeek(
        LocalDate periodStart, long submitted, long issued, long autoDecisions, long manualDecisions) {

    public DashboardWeek {
        Objects.requireNonNull(periodStart, "periodStart");
    }

    /** Одна неделя может прийти из нескольких источников: подачи, выдачи и решения. */
    public DashboardWeek addCounts(DashboardWeek other) {
        if (!periodStart.equals(other.periodStart)) {
            throw new IllegalArgumentException(
                    "Нельзя сложить разные недели: " + periodStart + " и " + other.periodStart);
        }
        return new DashboardWeek(
                periodStart,
                submitted + other.submitted,
                issued + other.issued,
                autoDecisions + other.autoDecisions,
                manualDecisions + other.manualDecisions);
    }
}
