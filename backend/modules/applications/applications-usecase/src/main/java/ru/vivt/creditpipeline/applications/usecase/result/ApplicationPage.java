package ru.vivt.creditpipeline.applications.usecase.result;

import java.util.List;

/** Страница реестра вместе с метаданными. */
public record ApplicationPage(
        List<ApplicationListItem> content, int page, int size, long totalElements, int totalPages) {}
