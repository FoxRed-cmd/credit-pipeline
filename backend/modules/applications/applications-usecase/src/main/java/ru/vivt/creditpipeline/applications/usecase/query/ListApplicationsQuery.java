package ru.vivt.creditpipeline.applications.usecase.query;

import java.time.LocalDate;
import java.util.List;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DecisionMode;

/**
 * Параметры реестра; сортировка остаётся строкой, как в контракте. Пустые фильтры — не
 * заданы; {@code clientName} ищется по фамилии через {@code clients-api}.
 */
public record ListApplicationsQuery(
        int page,
        int size,
        String sort,
        String scope,
        List<ApplicationStatus> statuses,
        LocalDate createdFrom,
        LocalDate createdTo,
        String clientName,
        DecisionMode mode) {

    public ListApplicationsQuery {
        statuses = statuses == null ? List.of() : List.copyOf(statuses);
    }
}
