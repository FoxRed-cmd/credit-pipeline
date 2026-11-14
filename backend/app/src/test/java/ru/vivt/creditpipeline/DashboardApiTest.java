package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.support.ApiIntegrationTest;

/**
 * Дашборд (тикет 11): доступ по ролям и сверка всех агрегатов с ручным подсчётом по строкам
 * базы, а не с повторным SQL-запросом реализации.
 */
class DashboardApiTest extends ApiIntegrationTest {

    private static final ZoneOffset UTC = ZoneOffset.UTC;
    private static final int SERIES_WEEKS = 5;
    private static final int SERIES_DAYS = 30;

    @Test
    void dashboardIsAvailableOnlyToOfficerAndAdmin() throws Exception {
        assertThat(get("/api/v1/dashboard/summary", null).statusCode()).isEqualTo(401);
        assertThat(get("/api/v1/dashboard/summary", token("CLIENT")).statusCode())
                .isEqualTo(403);
        assertThat(get("/api/v1/dashboard/summary", token("OFFICER")).statusCode())
                .isEqualTo(200);
        assertThat(get("/api/v1/dashboard/summary", token("ADMIN")).statusCode())
                .isEqualTo(200);
    }

    @Test
    void summaryMatchesManualAggregationOfDatabaseRows() throws Exception {
        OffsetDateTime now = OffsetDateTime.now(UTC).withNano(0);

        long draft = seedApplication("DRAFT", null, null, null, null, "100000.00", now.minusHours(2));
        long autoApproved = seedApplication(
                "APPROVED", 720, now.minusDays(2), now.minusDays(1), "AUTO", "600000.00", now.minusDays(2));
        long manualSigned = seedApplication(
                "CONTRACT_SIGNED", 640, now.minusDays(9), now.minusDays(8), "MANUAL", "450000.00", now.minusDays(9));
        long issued = seedApplication(
                "ISSUED", 800, now.minusDays(6), now.minusDays(5), "MANUAL", "300000.00", now.minusDays(6));
        long cancelled = seedApplication(
                "CANCELLED", 500, now.minusDays(3), now.minusDays(3), "AUTO", "200000.00", now.minusDays(3));
        long expired = seedApplication(
                "EXPIRED", 610, now.minusDays(40), now.minusDays(39), "AUTO", "250000.00", now.minusDays(40));
        long rejected = seedApplication(
                "REJECTED", 300, now.minusDays(2), now.minusDays(2), "AUTO", "150000.00", now.minusDays(2));
        // На границе окна: подано и решено за минуту до его начала — в ряд за 30 дней не входит.
        OffsetDateTime outsideSeries =
                now.toLocalDate().minusDays(29).atStartOfDay().atOffset(UTC).minusMinutes(1);
        long outsideSeriesApplication =
                seedApplication("REJECTED", 410, outsideSeries, outsideSeries, "AUTO", "110000.00", outsideSeries);

        seedDecision(autoApproved, true, "600000.00", "AUTO", now.minusDays(1));
        seedDecision(manualSigned, true, "450000.00", "MANUAL", now.minusDays(8));
        seedDecision(issued, true, "300000.00", "MANUAL", now.minusDays(5));
        seedDecision(cancelled, true, "200000.00", "AUTO", now.minusDays(3));
        seedDecision(expired, true, "250000.00", "AUTO", now.minusDays(39));
        seedDecision(rejected, false, null, "AUTO", now.minusDays(2));
        seedDecision(outsideSeriesApplication, false, null, "AUTO", outsideSeries);
        seedIssuedHistory(issued, now.minusDays(4));

        Expected expected = manualAggregation(now);

        var response = get("/api/v1/dashboard/summary", token("OFFICER"));
        assertThat(response.statusCode()).isEqualTo(200);
        String body = response.body();

        Map<String, Integer> byStatus = JsonPath.read(body, "$.byStatus");
        assertThat(byStatus).hasSize(ApplicationStatus.values().length);
        assertThat(byStatus).containsAllEntriesOf(expected.byStatus());
        assertThat(byStatus.get("CANCELLED"))
                .as("в распределении видны отказы клиентов")
                .isPositive();
        assertThat(byStatus.get("EXPIRED"))
                .as("в распределении видны истёкшие одобрения")
                .isPositive();

        assertThat(((Number) JsonPath.read(body, "$.approvedSum")).doubleValue())
                .isCloseTo(expected.approvedSum().doubleValue(), offset(0.001));
        assertThat(expected.approvedSum()).isGreaterThanOrEqualTo(new BigDecimal("1800000.00"));
        assertThat(((Number) JsonPath.read(body, "$.avgScore")).doubleValue())
                .isCloseTo(expected.avgScore(), offset(0.01));
        assertThat(((Number) JsonPath.read(body, "$.conversionRate")).doubleValue())
                .isCloseTo(expected.conversionRate(), offset(0.01));
        assertThat(((Number) JsonPath.read(body, "$.stpShare")).doubleValue())
                .isCloseTo(expected.stpShare(), offset(0.01));
        assertThat(((Number) JsonPath.read(body, "$.avgAutoProcessingHours")).doubleValue())
                .isCloseTo(expected.avgAutoProcessingHours(), offset(0.01));

        List<Map<String, Object>> series = JsonPath.read(body, "$.series");
        assertThat(series).hasSize(SERIES_WEEKS);
        for (int index = 0; index < SERIES_WEEKS; index++) {
            WeekExpected week = expected.series().get(index);
            Map<String, Object> point = series.get(index);
            assertThat(point.get("periodStart")).isEqualTo(week.periodStart().toString());
            assertThat(((Number) point.get("submitted")).intValue())
                    .as("подано за неделю %s", week.periodStart())
                    .isEqualTo(week.submitted());
            assertThat(((Number) point.get("issued")).intValue())
                    .as("выдано за неделю %s", week.periodStart())
                    .isEqualTo(week.issued());
            assertThat(((Number) point.get("autoDecisions")).intValue())
                    .as("авторешения за неделю %s", week.periodStart())
                    .isEqualTo(week.autoDecisions());
            assertThat(((Number) point.get("manualDecisions")).intValue())
                    .as("ручные решения за неделю %s", week.periodStart())
                    .isEqualTo(week.manualDecisions());
        }

        // Отдельные строки-семена действительно попали в агрегаты, а не потерялись в общих данных.
        assertThat(byStatus.get("CONTRACT_SIGNED")).isPositive();
        assertThat(byStatus.get("DRAFT")).isPositive();
        assertThat(byStatus.get("REJECTED")).isPositive();
        assertThat(byStatus.get("ISSUED")).isPositive();
        assertThat(draft).isPositive();
    }

    private Expected manualAggregation(OffsetDateTime now) {
        LocalDate currentWeek = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<LocalDate> weeks = new ArrayList<>();
        for (int index = 0; index < SERIES_WEEKS; index++) {
            weeks.add(currentWeek.minusWeeks(SERIES_WEEKS - 1L - index));
        }
        long[] submittedByWeek = new long[SERIES_WEEKS];
        long[] issuedByWeek = new long[SERIES_WEEKS];
        long[] autoByWeek = new long[SERIES_WEEKS];
        long[] manualByWeek = new long[SERIES_WEEKS];
        OffsetDateTime seriesStart =
                now.toLocalDate().minusDays(SERIES_DAYS - 1L).atStartOfDay().atOffset(UTC);

        Map<String, Integer> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            byStatus.put(status.name(), 0);
        }
        BigDecimal scoreSum = BigDecimal.ZERO;
        long scoredCount = 0;
        long submittedCount = 0;
        long issuedCount = 0;
        long autoDecisions = 0;
        long manualDecisions = 0;
        BigDecimal autoSeconds = BigDecimal.ZERO;
        long autoSamples = 0;

        List<ApplicationFact> applications = jdbc.query(
                "select status, current_score, submitted_at, decided_at, decision_mode "
                        + "from applications.credit_applications",
                (resultSet, rowNumber) -> new ApplicationFact(
                        resultSet.getString("status"),
                        resultSet.getBigDecimal("current_score"),
                        resultSet.getObject("submitted_at", OffsetDateTime.class),
                        resultSet.getObject("decided_at", OffsetDateTime.class),
                        resultSet.getString("decision_mode")));
        for (ApplicationFact application : applications) {
            byStatus.merge(application.status(), 1, Integer::sum);
            if (application.score() != null) {
                scoreSum = scoreSum.add(application.score());
                scoredCount++;
            }
            if (application.submittedAt() != null) {
                submittedCount++;
                addToWeek(weeks, submittedByWeek, application.submittedAt(), seriesStart);
            }
            if ("ISSUED".equals(application.status())) {
                issuedCount++;
            }
            if (application.decidedAt() != null && application.decisionMode() != null) {
                if ("AUTO".equals(application.decisionMode())) {
                    autoDecisions++;
                    addToWeek(weeks, autoByWeek, application.decidedAt(), seriesStart);
                    if (application.submittedAt() != null) {
                        autoSeconds = autoSeconds.add(BigDecimal.valueOf(
                                java.time.Duration.between(application.submittedAt(), application.decidedAt())
                                        .toSeconds()));
                        autoSamples++;
                    }
                } else {
                    manualDecisions++;
                    addToWeek(weeks, manualByWeek, application.decidedAt(), seriesStart);
                }
            }
        }

        List<OffsetDateTime> issuedEvents = jdbc.query(
                "select changed_at from applications.application_status_history "
                        + "where to_status = 'ISSUED' and changed_at >= ?",
                (resultSet, rowNumber) -> resultSet.getObject("changed_at", OffsetDateTime.class),
                seriesStart);
        issuedEvents.forEach(event -> addToWeek(weeks, issuedByWeek, event, seriesStart));

        BigDecimal approvedSum = jdbc.queryForObject(
                "select coalesce(sum(approved_amount), 0) from decision.credit_decisions where decision = 'APPROVED'",
                BigDecimal.class);
        long decisions = autoDecisions + manualDecisions;
        List<WeekExpected> series = new ArrayList<>();
        for (int index = 0; index < SERIES_WEEKS; index++) {
            series.add(new WeekExpected(
                    weeks.get(index),
                    (int) submittedByWeek[index],
                    (int) issuedByWeek[index],
                    (int) autoByWeek[index],
                    (int) manualByWeek[index]));
        }
        return new Expected(
                byStatus,
                approvedSum,
                scoredCount == 0 ? 0 : round(scoreSum.doubleValue() / scoredCount),
                percentage(issuedCount, submittedCount),
                percentage(autoDecisions, decisions),
                autoSamples == 0 ? 0 : round(autoSeconds.doubleValue() / autoSamples / 3600.0),
                series);
    }

    private static void addToWeek(List<LocalDate> weeks, long[] buckets, OffsetDateTime moment, OffsetDateTime since) {
        if (moment.isBefore(since)) {
            return;
        }
        LocalDate date = moment.withOffsetSameInstant(UTC).toLocalDate();
        LocalDate week = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int index = weeks.indexOf(week);
        if (index >= 0) {
            buckets[index]++;
        }
    }

    private static double percentage(long part, long total) {
        return total == 0 ? 0 : round(part * 100.0 / total);
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private long seedApplication(
            String status,
            Integer score,
            OffsetDateTime submittedAt,
            OffsetDateTime decidedAt,
            String decisionMode,
            String amount,
            OffsetDateTime createdAt) {
        String number = "КЗ-2026-%06d".formatted(ThreadLocalRandom.current().nextInt(1, 1_000_000));
        OffsetDateTime approvalExpiresAt =
                "APPROVED".equals(status) && decidedAt != null ? decidedAt.plusDays(14) : null;
        return jdbc.queryForObject(
                """
                insert into applications.credit_applications
                    (number, client_id, amount, term_months, purpose, status, current_score,
                     created_at, updated_at, submitted_at, decided_at, approval_expires_at, decision_mode)
                values (?, ?, ?, 36, 'Проверка дашборда', ?, ?, ?, ?, ?, ?, ?, ?)
                returning id
                """,
                Long.class,
                number,
                -9_000_000L - ThreadLocalRandom.current().nextInt(1_000_000),
                new BigDecimal(amount),
                status,
                score,
                createdAt,
                createdAt,
                submittedAt,
                decidedAt,
                approvalExpiresAt,
                decisionMode);
    }

    private void seedDecision(
            long applicationId, boolean approved, String approvedAmount, String mode, OffsetDateTime decidedAt) {
        jdbc.update(
                """
                insert into decision.credit_decisions
                    (application_id, decision, reason, approved_amount, approved_term_months,
                     interest_rate, mode, decided_by, created_at)
                values (?, ?, 'проверка дашборда', ?, ?, ?, ?, ?, ?)
                """,
                applicationId,
                approved ? "APPROVED" : "REJECTED",
                approved ? new BigDecimal(approvedAmount) : null,
                approved ? 36 : null,
                approved ? new BigDecimal("18.50") : null,
                mode,
                "MANUAL".equals(mode) ? 1L : null,
                decidedAt);
    }

    private void seedIssuedHistory(long applicationId, OffsetDateTime issuedAt) {
        jdbc.update("""
                insert into applications.application_status_history
                    (application_id, from_status, to_status, event, changed_at)
                values (?, 'CONTRACT_SIGNED', 'ISSUED', 'issue', ?)
                """, applicationId, issuedAt);
    }

    private record ApplicationFact(
            String status,
            BigDecimal score,
            OffsetDateTime submittedAt,
            OffsetDateTime decidedAt,
            String decisionMode) {}

    private record WeekExpected(
            LocalDate periodStart, int submitted, int issued, int autoDecisions, int manualDecisions) {}

    private record Expected(
            Map<String, Integer> byStatus,
            BigDecimal approvedSum,
            double avgScore,
            double conversionRate,
            double stpShare,
            double avgAutoProcessingHours,
            List<WeekExpected> series) {}
}
