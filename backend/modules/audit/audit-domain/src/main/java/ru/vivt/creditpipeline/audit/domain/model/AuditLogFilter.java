package ru.vivt.creditpipeline.audit.domain.model;

import java.time.OffsetDateTime;

/**
 * Условия чтения журнала: период {@code [from, to)} по времени, автор и действие.
 * {@code null} в любом поле означает «без ограничения».
 */
public record AuditLogFilter(OffsetDateTime from, OffsetDateTime to, Long actorId, String action) {}
