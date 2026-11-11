package ru.vivt.creditpipeline.core.application.query;

import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;

/** Параметры реестра; сортировка остаётся строкой, как в контракте. */
public record ListApplicationsQuery(int page, int size, String sort, String scope, ApplicationStatus status) {}
