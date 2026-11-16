package ru.vivt.creditpipeline.audit.api.model;

/** Действия, которые попадают в журнал аудита (CHECK в {@code audit.audit_log}). */
public enum AuditAction {
    LOGIN,
    LOGOUT,
    CREATE,
    UPDATE,
    DELETE,
    STATUS_CHANGE,
    DECISION,
    SIGN,
    DECLINE,
    EXPIRE,
    ISSUE,
    IDENTITY_CODE_SENT,
    IDENTITY_CONFIRMED,
    IDENTITY_FAILED,
    PROFILE_LOCKED
}
