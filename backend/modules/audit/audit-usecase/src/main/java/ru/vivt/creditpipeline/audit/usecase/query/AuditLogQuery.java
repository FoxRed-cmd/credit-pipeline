package ru.vivt.creditpipeline.audit.usecase.query;

import java.time.LocalDate;

/**
 * Фильтры админского журнала. Даты включают весь день; {@code action} — имя действия
 * из CHECK-списка {@code audit.audit_log}.
 */
public record AuditLogQuery(LocalDate from, LocalDate to, String actorEmail, String action) {}
