package ru.vivt.creditpipeline.audit.api.model;

import java.util.Map;

/** Запись аудита: кто, что и над чем сделал; {@code actorId} пуст у системных действий. */
public record AuditEntry(
        Long actorId, AuditAction action, String entityType, Long entityId, Map<String, Object> details) {}
