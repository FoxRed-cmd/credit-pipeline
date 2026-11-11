package ru.vivt.creditpipeline.applications.usecase.query;

import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

/** Параметры реестра; сортировка остаётся строкой, как в контракте. */
public record ListApplicationsQuery(int page, int size, String sort, String scope, ApplicationStatus status) {}
