package ru.vivt.creditpipeline.audit.usecase.port.out;

import ru.vivt.creditpipeline.audit.domain.model.AuditLogFilter;
import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;
import ru.vivt.creditpipeline.audit.usecase.result.AuditRecordPage;

/** Сохранение записи аудита и чтение журнала для админки. */
public interface AuditLogRepository {

    void save(AuditRecord record);

    /** Новые записи сверху; {@code page} нумеруется с нуля. */
    AuditRecordPage findPage(AuditLogFilter filter, int page, int size);
}
