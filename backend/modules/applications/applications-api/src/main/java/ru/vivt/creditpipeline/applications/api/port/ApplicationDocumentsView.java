package ru.vivt.creditpipeline.applications.api.port;

import java.util.List;
import ru.vivt.creditpipeline.applications.api.model.DocumentSummary;

/** Срез документов заявки для карточки; реализуется модулем документов. */
public interface ApplicationDocumentsView {

    List<DocumentSummary> list(long applicationId);
}
