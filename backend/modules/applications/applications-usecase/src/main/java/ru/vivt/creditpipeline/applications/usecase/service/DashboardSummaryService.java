package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.domain.model.DashboardSummary;
import ru.vivt.creditpipeline.applications.domain.model.DashboardTotals;
import ru.vivt.creditpipeline.applications.domain.service.DashboardMetrics;
import ru.vivt.creditpipeline.applications.usecase.port.in.GetDashboardSummary;
import ru.vivt.creditpipeline.applications.usecase.port.out.DashboardReadModel;
import ru.vivt.creditpipeline.decision.api.port.DecisionStatistics;

/**
 * Сценарий дашборда: собирает агрегаты заявок, объём одобренных решений из соседнего
 * модуля и раскладывает события по последним пяти неделям в окне 30 дней.
 */
@Service
@Transactional(readOnly = true)
public class DashboardSummaryService implements GetDashboardSummary {

    /** Текущая неделя и четыре предыдущих: ряд «за 30 дней» в недельных точках. */
    private static final int SERIES_WEEKS = 5;

    /** Окно ряда: ровно 30 календарных дней, включая сегодняшний. */
    private static final int SERIES_DAYS = 30;

    private final DashboardReadModel readModel;
    private final DecisionStatistics decisionStatistics;
    private final Clock clock;

    public DashboardSummaryService(DashboardReadModel readModel, DecisionStatistics decisionStatistics, Clock clock) {
        this.readModel = readModel;
        this.decisionStatistics = decisionStatistics;
        this.clock = clock;
    }

    @Override
    public DashboardSummary get() {
        LocalDate today = LocalDate.now(clock);
        LocalDate currentWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<LocalDate> weeks = IntStream.range(0, SERIES_WEEKS)
                .mapToObj(index -> currentWeek.minusWeeks(SERIES_WEEKS - 1L - index))
                .toList();
        // Точки выровнены по понедельникам, но события старше 30 дней в ряд не попадают:
        // первая точка может быть неполной неделей.
        OffsetDateTime since = today.minusDays(SERIES_DAYS - 1L).atStartOfDay().atOffset(ZoneOffset.UTC);
        DashboardTotals totals = readModel.totals();
        return DashboardMetrics.summarise(
                readModel.countByStatus(),
                decisionStatistics.approvedAmountSum(),
                totals,
                weeks,
                readModel.series(since));
    }
}
