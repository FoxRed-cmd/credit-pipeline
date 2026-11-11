package ru.vivt.creditpipeline.applications.usecase.query;

import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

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
        ApplicationStatus status,
        int page,
        int size,
        SortOrder sort) {}
