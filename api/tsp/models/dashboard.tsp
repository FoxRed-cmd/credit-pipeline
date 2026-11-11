namespace CreditPipeline;

@doc("Точка недельного ряда «подано / выдано».")
model DashboardSeriesPoint {
  periodStart: plainDate;
  submitted: int32;
  issued: int32;
}

@doc("Сводка для дашборда.")
model DashboardSummaryDto {
  @doc("Количество заявок по статусам.")
  byStatus: Record<int32>;

  approvedSum: float64;
  avgScore: float64;

  @doc("Конверсия из поданных в выданные, проценты.")
  conversionRate: float64;

  @doc("Ряд за последние 30 дней.")
  series: DashboardSeriesPoint[];
}
