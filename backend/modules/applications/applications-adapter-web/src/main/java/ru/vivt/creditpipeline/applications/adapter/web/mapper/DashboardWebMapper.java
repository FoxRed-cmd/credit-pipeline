package ru.vivt.creditpipeline.applications.adapter.web.mapper;

import java.util.LinkedHashMap;
import java.util.Map;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import ru.vivt.creditpipeline.api.model.DashboardSeriesPoint;
import ru.vivt.creditpipeline.api.model.DashboardSummaryDto;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DashboardSummary;
import ru.vivt.creditpipeline.applications.domain.model.DashboardWeek;

/** КPI дашборда в сгенерированном контракте: enum-статусы становятся ключами карты. */
@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface DashboardWebMapper {

    @Mapping(target = "byStatus", source = "byStatus", qualifiedByName = "statusCounts")
    @Mapping(target = "avgScore", source = "averageScore")
    @Mapping(target = "avgAutoProcessingHours", source = "averageAutoProcessingHours")
    DashboardSummaryDto toDto(DashboardSummary summary);

    DashboardSeriesPoint toSeriesPoint(DashboardWeek week);

    @Named("statusCounts")
    default Map<String, Integer> statusCounts(Map<ApplicationStatus, Long> counts) {
        Map<String, Integer> result = new LinkedHashMap<>();
        counts.forEach((status, count) -> result.put(status.name(), Math.toIntExact(count)));
        return result;
    }
}
