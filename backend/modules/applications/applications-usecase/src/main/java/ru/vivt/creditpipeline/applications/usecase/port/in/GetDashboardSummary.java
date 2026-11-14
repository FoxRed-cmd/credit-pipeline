package ru.vivt.creditpipeline.applications.usecase.port.in;

import ru.vivt.creditpipeline.applications.domain.model.DashboardSummary;

/** Входной порт дашборда: сводка по конвейеру за текущий момент. */
public interface GetDashboardSummary {

    DashboardSummary get();
}
