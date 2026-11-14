package ru.vivt.creditpipeline.applications.usecase.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DashboardTotals;
import ru.vivt.creditpipeline.applications.domain.model.DashboardWeek;

/**
 * Агрегаты заявок для дашборда. Отдельный порт от реестра: сценарий дашборда читает
 * суммы и счётчики, а не карточки и страницы.
 */
public interface DashboardReadModel {

    /** Количество заявок по каждому статусу; статусы без заявок приходят с нулём. */
    Map<ApplicationStatus, Long> countByStatus();

    /** Суммы и счётчики KPI по всем заявкам. */
    DashboardTotals totals();

    /** События «подано», «выдано» и решения, сгруппированные по неделям не раньше {@code since}. */
    List<DashboardWeek> series(OffsetDateTime since);
}
