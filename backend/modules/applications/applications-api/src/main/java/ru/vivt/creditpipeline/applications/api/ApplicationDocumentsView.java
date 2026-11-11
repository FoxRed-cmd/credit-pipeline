package ru.vivt.creditpipeline.applications.api;

import java.util.List;

/** Срез документов заявки для карточки; реализуется модулем документов. */
public interface ApplicationDocumentsView {

    List<DocumentSummary> list(long applicationId);
}
