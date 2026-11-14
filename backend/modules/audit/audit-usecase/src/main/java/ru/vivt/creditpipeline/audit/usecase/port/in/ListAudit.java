package ru.vivt.creditpipeline.audit.usecase.port.in;

import ru.vivt.creditpipeline.audit.usecase.query.AuditLogQuery;
import ru.vivt.creditpipeline.audit.usecase.result.AuditPage;

/** Входной порт админки: журнал действий с фильтрами и пагинацией. */
public interface ListAudit {

    AuditPage list(AuditLogQuery query, int page, int size);
}
