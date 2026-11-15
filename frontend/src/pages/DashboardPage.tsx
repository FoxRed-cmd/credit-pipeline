import { Card, Col, Row } from "react-bootstrap";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { ApplicationStatus, DashboardSeriesPoint } from "../api/generated";
import { useDashboardSummary } from "../api/hooks";
import { useProblem } from "../api/useProblem";
import { ErrorPanel, LoadingBlock } from "../components/Feedback";
import { EmptyState, PageHeader } from "../components/PageChrome";
import { formatMoney } from "../format";
import { STATUS_LABELS } from "../status";

const STATUS_ORDER = Object.keys(STATUS_LABELS) as ApplicationStatus[];

const STATUS_COLORS: Record<ApplicationStatus, string> = {
  DRAFT: "#9aa4ad",
  SUBMITTED: "#4f8fbf",
  DOCUMENT_CHECK: "#3f7fa8",
  NEEDS_DOCUMENTS: "#d6a441",
  SCORING: "#7d8fb3",
  UNDER_REVIEW: "#c58a2c",
  APPROVED: "#3f8f6b",
  REJECTED: "#b5524b",
  CANCELLED: "#6d5c55",
  EXPIRED: "#8a7a6e",
  CONTRACT_SIGNED: "#0f6b5c",
  ISSUED: "#0a5449",
};

const numberFormatter = new Intl.NumberFormat("ru-RU", { maximumFractionDigits: 1 });
const weekFormatter = new Intl.DateTimeFormat("ru-RU", { day: "2-digit", month: "2-digit" });

interface WeekPoint extends DashboardSeriesPoint {
  label: string;
}

export function DashboardPage() {
  const summaryQuery = useDashboardSummary();
  const problem = useProblem(summaryQuery.error);

  if (summaryQuery.isPending) {
    return <LoadingBlock label="Считаем показатели конвейера…" />;
  }

  if (summaryQuery.error || !summaryQuery.data) {
    return problem ? (
      <ErrorPanel problem={problem} onRetry={() => void summaryQuery.refetch()} />
    ) : (
      <LoadingBlock label="Считаем показатели конвейера…" />
    );
  }

  const summary = summaryQuery.data;
  const byStatus = summary.byStatus;
  const total = STATUS_ORDER.reduce((sum, status) => sum + (byStatus[status] ?? 0), 0);
  const approved =
    (byStatus.APPROVED ?? 0) + (byStatus.CONTRACT_SIGNED ?? 0) + (byStatus.ISSUED ?? 0);
  const issued = byStatus.ISSUED ?? 0;
  const statusLegend = STATUS_ORDER.map((status) => ({
    status,
    label: STATUS_LABELS[status],
    value: byStatus[status] ?? 0,
  }));
  const statusData = statusLegend.filter((item) => item.value > 0);
  const series: WeekPoint[] = summary.series.map((point) => ({
    ...point,
    label: formatWeek(point.periodStart),
  }));

  return (
    <>
      <PageHeader
        eyebrow="Аналитика"
        title="Дашборд"
        description="Сводка по конвейеру: где заявки, сколько прошло без человека и как быстро."
      />

      {total === 0 ? (
        <EmptyState
          title="Заявок пока нет"
          description="KPI и графики появятся, как только клиенты начнут подавать заявки."
        />
      ) : (
        <>
          <section className="dashboard-kpis" aria-label="Ключевые показатели">
            <Kpi label="Заявок всего" value={number(total)} hint="все статусы, включая черновики" />
            <Kpi label="Одобрено" value={number(approved)} hint="включая подписанные и выданные" />
            <Kpi label="Выдано" value={number(issued)} hint="заявки в статусе ISSUED" />
            <Kpi label="Конверсия" value={percent(summary.conversionRate)} hint="подано → выдано" />
            <Kpi
              label="Средний балл"
              value={number(Math.round(summary.avgScore))}
              hint="по заявкам со скорингом"
            />
            <Kpi
              label="Доля STP"
              value={percent(summary.stpShare)}
              hint="заявок, дошедших до решения, без человека"
            />
            <Kpi
              label="Автопрохождение"
              value={duration(summary.avgAutoProcessingHours)}
              hint="от подачи до решения"
            />
            <Kpi
              label="Сумма одобренных"
              value={formatMoney(summary.approvedSum)}
              hint="включая истёкшие и отменённые"
            />
          </section>

          <Row className="g-3 dashboard-charts">
            <Col lg={4}>
              <Card className="chart-card">
                <Card.Body>
                  <h2>Распределение по статусам</h2>
                  <p className="chart-card__hint">
                    Включая отказ клиента и истёкшие одобрения — видно, где заявки остановились.
                  </p>
                  {statusData.length === 0 ? (
                    <ChartEmpty />
                  ) : (
                    <div className="chart-frame">
                      <ResponsiveContainer width="100%" height="100%">
                        <PieChart>
                          <Pie
                            data={statusData}
                            dataKey="value"
                            nameKey="label"
                            innerRadius="52%"
                            outerRadius="80%"
                            paddingAngle={2}
                            isAnimationActive={false}
                            stroke="#ffffff"
                            strokeWidth={2}
                          >
                            {statusData.map((item) => (
                              <Cell key={item.status} fill={STATUS_COLORS[item.status]} />
                            ))}
                          </Pie>
                          <Tooltip formatter={(value) => [String(value), "Заявок"]} />
                        </PieChart>
                      </ResponsiveContainer>
                    </div>
                  )}
                  <ul className="chart-legend">
                    {statusLegend.map((item) => (
                      <li key={item.status}>
                        <span
                          className="chart-legend__dot"
                          style={{ background: STATUS_COLORS[item.status] }}
                        />
                        <span>{item.label}</span>
                        <strong>{number(item.value)}</strong>
                      </li>
                    ))}
                  </ul>
                </Card.Body>
              </Card>
            </Col>

            <Col lg={8}>
              <Card className="chart-card">
                <Card.Body>
                  <h2>Подано и выдано</h2>
                  <p className="chart-card__hint">Последние 30 дней по неделям.</p>
                  <div className="chart-frame chart-frame--wide">
                    <ResponsiveContainer width="100%" height="100%">
                      <LineChart data={series} margin={{ top: 8, right: 12, bottom: 0, left: -16 }}>
                        <CartesianGrid stroke="rgba(30, 35, 40, 0.09)" strokeDasharray="4 4" />
                        <XAxis dataKey="label" tickLine={false} axisLine={false} />
                        <YAxis allowDecimals={false} tickLine={false} axisLine={false} />
                        <Tooltip formatter={(value) => [String(value), "Заявок"]} />
                        <Line
                          type="monotone"
                          dataKey="submitted"
                          name="Подано"
                          stroke="#2547e0"
                          strokeWidth={2.5}
                          isAnimationActive={false}
                          dot={{ r: 3 }}
                          activeDot={{ r: 5 }}
                        />
                        <Line
                          type="monotone"
                          dataKey="issued"
                          name="Выдано"
                          stroke="#a56100"
                          strokeWidth={2.5}
                          isAnimationActive={false}
                          dot={{ r: 3 }}
                          activeDot={{ r: 5 }}
                        />
                      </LineChart>
                    </ResponsiveContainer>
                  </div>
                </Card.Body>
              </Card>
            </Col>

            <Col lg={7}>
              <Card className="chart-card">
                <Card.Body>
                  <h2>Авто- и ручные решения</h2>
                  <p className="chart-card__hint">
                    Сколько решений приняла система, а сколько специалист.
                  </p>
                  <div className="chart-frame">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={series} margin={{ top: 8, right: 12, bottom: 0, left: -16 }}>
                        <CartesianGrid stroke="rgba(30, 35, 40, 0.09)" strokeDasharray="4 4" />
                        <XAxis dataKey="label" tickLine={false} axisLine={false} />
                        <YAxis allowDecimals={false} tickLine={false} axisLine={false} />
                        <Tooltip formatter={(value) => [String(value), "Решений"]} />
                        <Bar
                          dataKey="autoDecisions"
                          name="Авто"
                          fill="#2547e0"
                          radius={[6, 6, 0, 0]}
                          isAnimationActive={false}
                        />
                        <Bar
                          dataKey="manualDecisions"
                          name="Вручную"
                          fill="#a56100"
                          radius={[6, 6, 0, 0]}
                          isAnimationActive={false}
                        />
                      </BarChart>
                    </ResponsiveContainer>
                  </div>
                </Card.Body>
              </Card>
            </Col>

            <Col lg={5}>
              <Card className="chart-card chart-card--note">
                <Card.Body>
                  <h2>Как читать метрики</h2>
                  <dl className="dashboard-notes">
                    <dt>STP</dt>
                    <dd>
                      Доля заявок, дошедших до решения, которые система провела без специалиста:
                      автоматическое одобрение или отказ.
                    </dd>
                    <dt>Автопрохождение</dt>
                    <dd>Среднее время от подачи заявки до автоматического решения.</dd>
                    <dt>Конверсия</dt>
                    <dd>Отношение выданных кредитов ко всем поданным заявкам.</dd>
                  </dl>
                </Card.Body>
              </Card>
            </Col>
          </Row>
        </>
      )}
    </>
  );
}

function Kpi({ label, value, hint }: { label: string; value: string; hint: string }) {
  return (
    <Card className="kpi-card">
      <Card.Body>
        <p className="kpi-card__label">{label}</p>
        <p className="kpi-card__value">{value}</p>
        <p className="kpi-card__hint">{hint}</p>
      </Card.Body>
    </Card>
  );
}

function ChartEmpty() {
  return <p className="chart-empty">Нет данных для графика.</p>;
}

function formatWeek(periodStart: Date): string {
  return weekFormatter.format(periodStart);
}

function number(value: number): string {
  return numberFormatter.format(value);
}

function percent(value: number): string {
  return `${number(value)} %`;
}

function duration(hours: number): string {
  if (hours > 0 && hours < 1) {
    return `${Math.round(hours * 60)} мин`;
  }
  return `${number(hours)} ч`;
}
