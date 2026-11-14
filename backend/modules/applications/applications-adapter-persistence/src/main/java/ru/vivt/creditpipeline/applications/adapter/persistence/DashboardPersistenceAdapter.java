package ru.vivt.creditpipeline.applications.adapter.persistence;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DashboardTotals;
import ru.vivt.creditpipeline.applications.domain.model.DashboardWeek;
import ru.vivt.creditpipeline.applications.usecase.port.out.DashboardReadModel;

/**
 * Агрегаты дашборда по схеме applications. Отдельный от JPA-реестра адаптер: сводке нужны
 * {@code count/filter/sum}, а не сущности и страницы. Схему decision не читает — объём
 * одобренных решений приходит через {@code decision-api}.
 */
@Component
class DashboardPersistenceAdapter implements DashboardReadModel {

    private static final String STATUS_COUNTS_SQL = """
            select status, count(*) as total
            from applications.credit_applications
            group by status
            """;

    private static final String TOTALS_SQL = """
            select coalesce(sum(current_score), 0) as score_sum,
                   count(current_score) as scored_count,
                   count(submitted_at) as submitted_count,
                   count(*) filter (where status = 'ISSUED') as issued_count,
                   count(*) filter (where decision_mode = 'AUTO') as auto_decisions,
                   count(*) filter (where decision_mode = 'MANUAL') as manual_decisions,
                   coalesce(sum(extract(epoch from (decided_at - submitted_at)))
                            filter (where decision_mode = 'AUTO'
                                      and submitted_at is not null
                                      and decided_at is not null), 0) as auto_seconds,
                   count(*) filter (where decision_mode = 'AUTO'
                                    and submitted_at is not null
                                    and decided_at is not null) as auto_samples
            from applications.credit_applications
            """;

    /**
     * Один проход по трём источникам событий: подача, выдача и кредитное решение.
     * Неделя начинается в понедельник UTC — так же, как её строит сценарий.
     */
    private static final String SERIES_SQL = """
            select period_start,
                   count(*) filter (where kind = 'SUBMITTED') as submitted,
                   count(*) filter (where kind = 'ISSUED') as issued,
                   count(*) filter (where kind = 'AUTO') as auto_decisions,
                   count(*) filter (where kind = 'MANUAL') as manual_decisions
            from (
                select (date_trunc('week', submitted_at at time zone 'UTC'))::date as period_start,
                       'SUBMITTED' as kind
                from applications.credit_applications
                where submitted_at >= ?
                union all
                select (date_trunc('week', changed_at at time zone 'UTC'))::date as period_start,
                       'ISSUED' as kind
                from applications.application_status_history
                where to_status = 'ISSUED' and changed_at >= ?
                union all
                select (date_trunc('week', decided_at at time zone 'UTC'))::date as period_start,
                       case decision_mode when 'AUTO' then 'AUTO' else 'MANUAL' end as kind
                from applications.credit_applications
                where decided_at >= ? and decision_mode in ('AUTO', 'MANUAL')
            ) events
            group by period_start
            order by period_start
            """;

    private final JdbcTemplate jdbc;

    DashboardPersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<ApplicationStatus, Long> countByStatus() {
        Map<ApplicationStatus, Long> counts = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            counts.put(status, 0L);
        }
        jdbc.query(STATUS_COUNTS_SQL, resultSet -> {
            counts.put(ApplicationStatus.valueOf(resultSet.getString("status")), resultSet.getLong("total"));
        });
        return counts;
    }

    @Override
    public DashboardTotals totals() {
        return jdbc.queryForObject(
                TOTALS_SQL,
                (resultSet, rowNumber) -> new DashboardTotals(
                        resultSet.getBigDecimal("score_sum"),
                        resultSet.getLong("scored_count"),
                        resultSet.getLong("submitted_count"),
                        resultSet.getLong("issued_count"),
                        resultSet.getLong("auto_decisions"),
                        resultSet.getLong("manual_decisions"),
                        resultSet.getBigDecimal("auto_seconds"),
                        resultSet.getLong("auto_samples")));
    }

    @Override
    public List<DashboardWeek> series(OffsetDateTime since) {
        return jdbc.query(
                SERIES_SQL,
                (resultSet, rowNumber) -> new DashboardWeek(
                        resultSet.getObject("period_start", LocalDate.class),
                        resultSet.getLong("submitted"),
                        resultSet.getLong("issued"),
                        resultSet.getLong("auto_decisions"),
                        resultSet.getLong("manual_decisions")),
                since,
                since,
                since);
    }
}
