package ru.vivt.creditpipeline.audit.api.port;

import ru.vivt.creditpipeline.audit.api.model.AuditEntry;

/** Запись действия в журнал аудита в транзакции вызывающего сценария. */
public interface AuditRecorder {

    void record(AuditEntry entry);
}
