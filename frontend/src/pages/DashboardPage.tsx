import type { ReactNode } from "react";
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
import { formatPercent, formatPlural } from "../format";

interface Category {
  key: string;
  label: string;
  color: string;
  statuses: ApplicationStatus[];
}

/** Цвета токенов для SVG-атрибутов Recharts: var() в атрибутах SVG не раскрывается. */
const COLORS = {
  ok: "#12855a",
  accent: "#2547e0",
  warn: "#a56100",
  docs: "#d89424",
  info: "#1f6bb0",
  danger: "#c0322f",
  ink400: "#7c8794",
  ink300: "#a6b0bb",
  ink200: "#c8d0d8",
  line: "#e2e7ec",
} as const;

/** Категории кольцевой диаграммы: как в прототипе — от выдачи до отказов. */
const CATEGORIES: Category[] = [
  { key: "issued", label: "Выдан", color: COLORS.ok, statuses: ["ISSUED"] },
  {
    key: "approved",
    label: "Одобрен",
    color: COLORS.accent,
    statuses: ["APPROVED", "CONTRACT_SIGNED"],
  },
  { key: "review", label: "На рассмотрении", color: COLORS.warn, statuses: ["UNDER_REVIEW"] },
  { key: "docs", label: "Нужны документы", color: COLORS.docs, statuses: ["NEEDS_DOCUMENTS"] },
  {
    key: "processing",
    label: "В обработке",
    color: COLORS.info,
    statuses: ["SUBMITTED", "DOCUMENT_CHECK", "SCORING"],
  },
  { key: "rejected", label: "Отказ банка", color: COLORS.danger, statuses: ["REJECTED"] },
  { key: "cancelled", label: "Отказ клиента", color: COLORS.ink400, statuses: ["CANCELLED"] },
  { key: "expired", label: "Срок истёк", color: COLORS.ink200, statuses: ["EXPIRED"] },
];

const STATUS_ORDER = CATEGORIES.flatMap((category) => category.statuses);

const numberFormatter = new Intl.NumberFormat("ru-RU", { maximumFractionDigits: 1 });
const weekFormatter = new Intl.DateTimeFormat("ru-RU", { day: "2-digit", month: "2-digit" });

interface WeekPoint extends DashboardSeriesPoint {
  label: string;
}

function number(value: number): string {
  return numberFormatter.format(value);
}

function duration(hours: number): string {
  if (hours <= 0) {
    return "—";
  }
  if (hours < 1) {
    const minutes = Math.round(hours * 60);
    return minutes < 1 ? "меньше минуты" : `${minutes} мин`;
  }
  return `${number(hours)} ч`;
}

function formatWeek(periodStart: Date): string {
  return weekFormatter.format(periodStart);
}

interface StatCardProps {
  label: string;
  value: ReactNode;
  hint?: string;
  accent?: boolean;
  compact?: boolean;
}

function StatCard({ label, value, hint, accent = false, compact = false }: StatCardProps) {
  return (
    <div className={`stat-card${accent ? " stat-card--accent" : ""}`}>
      <div className="stat">
        <span className="stat__label">{label}</span>
        <span className={`stat__value${compact ? " stat__value--compact" : ""}`}>{value}</span>
        {hint ? <span className="stat__delta">{hint}</span> : null}
      </div>
    </div>
  );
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
  const draftCount = byStatus.DRAFT ?? 0;
  const total = STATUS_ORDER.reduce((sum, status) => sum + (byStatus[status] ?? 0), 0);
  const issued = byStatus.ISSUED ?? 0;
  const approved = (byStatus.APPROVED ?? 0) + (byStatus.CONTRACT_SIGNED ?? 0) + issued;
  const underReview = byStatus.UNDER_REVIEW ?? 0;

  const categories = CATEGORIES.map((category) => ({
    ...category,
    value: category.statuses.reduce((sum, status) => sum + (byStatus[status] ?? 0), 0),
  }));
  const statusData = categories.filter((category) => category.value > 0);

  const series: WeekPoint[] = summary.series.map((point) => ({
    ...point,
    label: formatWeek(point.periodStart),
  }));
  const barData = series.slice(-4);

  return (
    <>
      <PageHeader
        title="Дашборд"
        description="Сводка по конвейеру за всё время демонстрационного стенда."
      />

      {total === 0 ? (
        <EmptyState
          title="Заявок пока нет"
          description="KPI и графики появятся, как только клиенты начнут подавать заявки."
        />
      ) : (
        <>
          <div className="stat-grid">
            <StatCard
              label="Заявок всего"
              value={number(total)}
              hint={draftCount > 0 ? "без черновиков" : "все заявки"}
            />
            <StatCard label="Выдано кредитов" value={number(issued)} hint="из одобренных заявок" />
            <StatCard
              label="Конверсия в выдачу"
              value={formatPercent(summary.conversionRate, 1)}
              hint={`${number(approved)} одобрено`}
            />
            <StatCard
              label="Доля STP"
              value={formatPercent(summary.stpShare, 1)}
              hint="автоматических решений"
              accent
            />
          </div>

          <div className="dash-grid" style={{ marginTop: "var(--space-4)" }}>
            <section className="panel chart-panel">
              <div className="panel__head">
                <div>
                  <div className="panel__title">Распределение по статусам</div>
                  <div className="panel__sub">Все заявки, кроме черновиков</div>
                </div>
              </div>
              <div className="panel__body">
                {statusData.length === 0 ? (
                  <p className="chart-empty">Нет данных для графика.</p>
                ) : (
                  <>
                    <div style={{ position: "relative", height: 230 }}>
                      <ResponsiveContainer width="100%" height="100%">
                        <PieChart>
                          <Pie
                            data={statusData}
                            dataKey="value"
                            nameKey="label"
                            innerRadius="63%"
                            outerRadius="88%"
                            startAngle={90}
                            endAngle={-270}
                            isAnimationActive={false}
                            stroke="none"
                          >
                            {statusData.map((item) => (
                              <Cell key={item.key} fill={item.color} />
                            ))}
                          </Pie>
                          <Tooltip formatter={(value) => [String(value), "Заявок"]} />
                        </PieChart>
                      </ResponsiveContainer>
                      <div
                        style={{
                          position: "absolute",
                          inset: 0,
                          display: "grid",
                          placeItems: "center",
                          pointerEvents: "none",
                        }}
                      >
                        <div style={{ textAlign: "center" }}>
                          <div className="mono" style={{ fontSize: 26, fontWeight: 500 }}>
                            {total}
                          </div>
                          <div className="meta">заявок</div>
                        </div>
                      </div>
                    </div>
                    <div
                      className="ds-row ds-row--wrap"
                      style={{ gap: "var(--space-2) var(--space-4)", marginTop: "var(--space-3)" }}
                    >
                      {statusData.map((item) => (
                        <span className="legend-item" key={item.key}>
                          <span className="legend-swatch" style={{ background: item.color }} />
                          {item.label} <b>{item.value}</b>
                        </span>
                      ))}
                    </div>
                  </>
                )}
              </div>
            </section>

            <section className="panel chart-panel">
              <div className="panel__head">
                <div>
                  <div className="panel__title">Решения: авто и вручную</div>
                  <div className="panel__sub">Последние четыре недели</div>
                </div>
              </div>
              <div className="panel__body">
                <div style={{ height: 230 }}>
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={barData} margin={{ top: 8, right: 8, bottom: 0, left: -16 }}>
                      <CartesianGrid stroke={COLORS.line} vertical={false} />
                      <XAxis dataKey="label" tickLine={false} axisLine={false} />
                      <YAxis allowDecimals={false} tickLine={false} axisLine={false} />
                      <Tooltip formatter={(value) => [String(value), "Решений"]} />
                      <Bar
                        dataKey="autoDecisions"
                        name="автоматически"
                        fill={COLORS.accent}
                        radius={[2, 2, 0, 0]}
                        isAnimationActive={false}
                      />
                      <Bar
                        dataKey="manualDecisions"
                        name="специалистом"
                        fill={COLORS.ink300}
                        radius={[2, 2, 0, 0]}
                        isAnimationActive={false}
                      />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
                <div
                  className="ds-row ds-row--wrap"
                  style={{ gap: "var(--space-2) var(--space-4)", marginTop: "var(--space-3)" }}
                >
                  <span className="legend-item">
                    <span className="legend-swatch" style={{ background: COLORS.accent }} />
                    автоматически
                  </span>
                  <span className="legend-item">
                    <span className="legend-swatch" style={{ background: COLORS.ink300 }} />
                    специалистом
                  </span>
                </div>
              </div>
            </section>

            <section className="panel chart-panel span-2">
              <div className="panel__head">
                <div>
                  <div className="panel__title">Подано и выдано по неделям</div>
                  <div className="panel__sub">Последние недели</div>
                </div>
                <div
                  className="ds-row ds-row--wrap"
                  style={{ gap: "var(--space-2) var(--space-4)" }}
                >
                  <span className="legend-item">
                    <span className="legend-swatch" style={{ background: COLORS.accent }} />
                    подано
                  </span>
                  <span className="legend-item">
                    <span className="legend-swatch" style={{ background: COLORS.ok }} />
                    выдано
                  </span>
                </div>
              </div>
              <div className="panel__body">
                <div style={{ height: 280 }}>
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={series} margin={{ top: 8, right: 12, bottom: 0, left: -16 }}>
                      <CartesianGrid stroke={COLORS.line} vertical={false} />
                      <XAxis dataKey="label" tickLine={false} axisLine={false} />
                      <YAxis allowDecimals={false} tickLine={false} axisLine={false} />
                      <Tooltip formatter={(value) => [String(value), "Заявок"]} />
                      <Line
                        type="monotone"
                        dataKey="submitted"
                        name="подано"
                        stroke={COLORS.accent}
                        strokeWidth={2}
                        isAnimationActive={false}
                        dot={{ r: 3, fill: COLORS.accent, strokeWidth: 0 }}
                        activeDot={{ r: 5 }}
                      />
                      <Line
                        type="monotone"
                        dataKey="issued"
                        name="выдано"
                        stroke={COLORS.ok}
                        strokeWidth={2}
                        isAnimationActive={false}
                        dot={{ r: 3, fill: COLORS.ok, strokeWidth: 0 }}
                        activeDot={{ r: 5 }}
                      />
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              </div>
            </section>
          </div>

          <div className="grid-3" style={{ marginTop: "var(--space-4)" }}>
            <div className="panel">
              <div className="panel__body">
                <div className="stat">
                  <span className="stat__label">Средний балл</span>
                  <span className="stat__value">{number(Math.round(summary.avgScore))}</span>
                  <span className="stat__delta">по заявкам со скорингом</span>
                </div>
              </div>
            </div>
            <div className="panel">
              <div className="panel__body">
                <div className="stat">
                  <span className="stat__label">Автопрохождение</span>
                  <span className="stat__value stat__value--compact">
                    {duration(summary.avgAutoProcessingHours)}
                  </span>
                  <span className="stat__delta">от отправки до решения</span>
                </div>
              </div>
            </div>
            <div className="panel">
              <div className="panel__body">
                <div className="stat">
                  <span className="stat__label">Очередь исключений</span>
                  <span className="stat__value">{number(underReview)}</span>
                  <span className="stat__delta">
                    {formatPlural(underReview, ["заявка ждёт", "заявки ждут", "заявок ждут"])}{" "}
                    специалиста
                  </span>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </>
  );
}
