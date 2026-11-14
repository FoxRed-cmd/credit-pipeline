package ru.vivt.creditpipeline.audit.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.audit.domain.model.AuditRecord;
import ru.vivt.creditpipeline.audit.usecase.port.out.AuditLogRepository;

/** Присоединяется к транзакции сценария: запись аудита откатывается вместе с действием. */
@Service
@Transactional
public class AuditRecordingService implements AuditRecorder {

    private final AuditLogRepository auditLog;
    private final Clock clock;

    public AuditRecordingService(AuditLogRepository auditLog, Clock clock) {
        this.auditLog = auditLog;
        this.clock = clock;
    }

    @Override
    public void record(AuditEntry entry) {
        auditLog.save(new AuditRecord(
                null,
                entry.actorId(),
                entry.action().name(),
                entry.entityType(),
                entry.entityId(),
                entry.details(),
                OffsetDateTime.now(clock)));
    }
}
