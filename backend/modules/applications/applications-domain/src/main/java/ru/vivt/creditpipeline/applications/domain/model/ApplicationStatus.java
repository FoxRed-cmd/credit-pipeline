package ru.vivt.creditpipeline.applications.domain.model;

/** Этап конвейера заявки (спека 01 §2.1). */
public enum ApplicationStatus {
    DRAFT,
    SUBMITTED,
    DOCUMENT_CHECK,
    NEEDS_DOCUMENTS,
    SCORING,
    UNDER_REVIEW,
    APPROVED,
    REJECTED,
    CANCELLED,
    EXPIRED,
    CONTRACT_SIGNED,
    ISSUED
}
