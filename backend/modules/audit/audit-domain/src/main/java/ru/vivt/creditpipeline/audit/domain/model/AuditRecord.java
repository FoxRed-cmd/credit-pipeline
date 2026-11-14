package ru.vivt.creditpipeline.audit.domain.model;

import java.time.OffsetDateTime;
import java.util.Map;

/** Запись журнала аудита в доменном виде; действие хранится строкой из CHECK-списка. */
public record AuditRecord(
        Long id,
        Long actorId,
        String action,
        String entityType,
        Long entityId,
        Map<String, Object> details,
        OffsetDateTime createdAt) {}
