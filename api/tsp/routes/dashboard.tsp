using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("Dashboard")
@doc("Сводка по конвейеру.")
interface Dashboard {
  @doc("KPI дашборда: статусы, суммы, конверсия, STP и ряд за 30 дней.")
  @get
  @route("/api/v1/dashboard/summary")
  getDashboardSummary(): DashboardSummaryDto;
}
