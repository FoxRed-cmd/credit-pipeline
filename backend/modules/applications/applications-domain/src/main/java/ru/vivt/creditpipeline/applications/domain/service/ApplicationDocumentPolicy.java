package ru.vivt.creditpipeline.applications.domain.service;

import java.util.List;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

/** Статусы, в которых клиент может загружать и удалять документы. */
public final class ApplicationDocumentPolicy {

    private static final List<ApplicationStatus> UPLOAD_STATUSES = List.of(
            ApplicationStatus.DRAFT,
            ApplicationStatus.SUBMITTED,
            ApplicationStatus.DOCUMENT_CHECK,
            ApplicationStatus.NEEDS_DOCUMENTS,
            ApplicationStatus.UNDER_REVIEW);

    private static final List<ApplicationStatus> DELETE_STATUSES =
            List.of(ApplicationStatus.DRAFT, ApplicationStatus.NEEDS_DOCUMENTS);

    private ApplicationDocumentPolicy() {}

    public static boolean canUpload(ApplicationStatus status) {
        return UPLOAD_STATUSES.contains(status);
    }

    public static boolean canDelete(ApplicationStatus status) {
        return DELETE_STATUSES.contains(status);
    }
}
