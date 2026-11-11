package ru.vivt.creditpipeline.core.application.query;

import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;

/**
 * Условия выборки в терминах приложения. Как их превратить в SQL/JPA — решает
 * out-адаптер, поэтому {@code Specification} сюда не протекает.
 */
public record ApplicationSearchCriteria(
        Long clientUserId,
        boolean clientOnly,
        boolean excludeDraft,
        boolean onlyExceptions,
        ApplicationStatus status,
        int page,
        int size,
        String sortProperty,
        boolean ascending) {}
