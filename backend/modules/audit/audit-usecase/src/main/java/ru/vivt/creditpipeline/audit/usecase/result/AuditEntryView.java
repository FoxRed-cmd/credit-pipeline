package ru.vivt.creditpipeline.audit.usecase.result;

import java.time.OffsetDateTime;
import java.util.Map;

/** Строка журнала для админки: к записи добавлен email автора, если он известен. */
public record AuditEntryView(
        Long id,
        String actorEmail,
        String action,
        String entityType,
        Long entityId,
        Map<String, Object> details,
        OffsetDateTime createdAt) {}
