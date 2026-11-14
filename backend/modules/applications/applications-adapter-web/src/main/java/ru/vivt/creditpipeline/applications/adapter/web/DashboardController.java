package ru.vivt.creditpipeline.applications.adapter.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.DashboardApi;
import ru.vivt.creditpipeline.api.model.DashboardSummaryDto;
import ru.vivt.creditpipeline.applications.adapter.web.mapper.DashboardWebMapper;
import ru.vivt.creditpipeline.applications.usecase.port.in.GetDashboardSummary;

/** Сводка по конвейеру для руководителя: только кредитный специалист и администратор. */
@RestController
public class DashboardController implements DashboardApi {

    private final GetDashboardSummary getDashboardSummary;
    private final DashboardWebMapper mapper;

    public DashboardController(GetDashboardSummary getDashboardSummary, DashboardWebMapper mapper) {
        this.getDashboardSummary = getDashboardSummary;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasAnyRole('OFFICER', 'ADMIN')")
    public ResponseEntity<DashboardSummaryDto> dashboardGetDashboardSummary() {
        return ResponseEntity.ok(mapper.toDto(getDashboardSummary.get()));
    }
}
