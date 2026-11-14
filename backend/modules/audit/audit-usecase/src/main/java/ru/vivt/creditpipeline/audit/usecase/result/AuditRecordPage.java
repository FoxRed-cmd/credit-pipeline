package ru.vivt.creditpipeline.audit.usecase.result;

import java.util.List;
import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;

/** Страница журнала и её полный размер: пагинация считается в адаптере хранения. */
public record AuditRecordPage(List<AuditRecord> content, long totalElements) {}
