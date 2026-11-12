package ru.vivt.creditpipeline.audit.usecase.port.out;

import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;

/** Сохранение записи аудита в неизменяемый журнал. */
public interface AuditLogRepository {

    void save(AuditRecord record);
}
