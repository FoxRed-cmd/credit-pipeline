namespace CreditPipeline;

@doc("Точка недельного ряда «подано / выдано / решения».")
model DashboardSeriesPoint {
  periodStart: plainDate;
  submitted: int32;
  issued: int32;

  @doc("Автоматические кредитные решения за неделю.")
  autoDecisions: int32;

  @doc("Решения, принятые специалистом за неделю.")
  manualDecisions: int32;
}

@doc("Сводка для дашборда.")
model DashboardSummaryDto {
  @doc("Количество заявок по статусам.")
  byStatus: Record<int32>;

  @doc("Сумма одобренных кредитов за всё время, включая отменённые и истёкшие предложения.")
  approvedSum: float64;

  avgScore: float64;

  @doc("Конверсия из поданных в выданные, проценты.")
  conversionRate: float64;

  @doc("Доля автоматических решений среди всех кредитных решений, проценты.")
  stpShare: float64;

  @doc("Среднее время автопрохождения от подачи до решения, часы.")
  avgAutoProcessingHours: float64;

  @doc("Ряд за последние 30 дней в недельных точках.")
  series: DashboardSeriesPoint[];
}
