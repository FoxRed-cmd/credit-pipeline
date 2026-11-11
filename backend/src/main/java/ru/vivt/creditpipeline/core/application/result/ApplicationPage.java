package ru.vivt.creditpipeline.core.application.result;

import java.util.List;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

/** Страница реестра вместе с метаданными. */
public record ApplicationPage(
        List<CreditApplication> content, int page, int size, long totalElements, int totalPages) {}
