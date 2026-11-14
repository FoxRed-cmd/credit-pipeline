package ru.vivt.creditpipeline.applications.usecase.port.in;

import java.util.List;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;

/** Запрос документов специалистом: {@code UNDER_REVIEW → NEEDS_DOCUMENTS}. */
public interface RequestDocumentsUseCase {

    CreditApplication requestDocuments(long applicationId, String comment, List<String> documentTypes);
}
