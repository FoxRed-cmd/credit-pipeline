package ru.vivt.creditpipeline.audit.usecase.result;

import java.util.List;

/** Страница журнала аудита; номера страниц начинаются с нуля. */
public record AuditPage(List<AuditEntryView> content, int page, int size, long totalElements, int totalPages) {}
