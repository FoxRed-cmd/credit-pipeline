package ru.vivt.creditpipeline.applications.usecase.query;

import java.time.OffsetDateTime;
import java.util.List;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.DecisionMode;

/**
 * Условия выборки в терминах приложения. Клиент задан {@code clientId}: идентификатор
 * пользователя резолвится в use case через {@code clients-api}, а не join-ом в адаптере.
 * Как превратить условия в SQL/JPA — решает out-адаптер, поэтому {@code Specification}
 * сюда не протекает.
 */
public record ApplicationSearchCriteria(
        Long clientId,
        boolean clientOnly,
        boolean excludeDraft,
        boolean onlyExceptions,
        List<ApplicationStatus> statuses,
        OffsetDateTime createdFrom,
        OffsetDateTime createdTo,
        List<Long> clientIds,
        DecisionMode decisionMode,
        int page,
        int size,
        SortOrder sort) {}
