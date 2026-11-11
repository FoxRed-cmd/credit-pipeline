package ru.vivt.creditpipeline.core.application.result;

import java.util.List;
import ru.vivt.creditpipeline.applications.api.DocumentSummary;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;

/** Карточка заявки: агрегат, анкета, документы, история и доступные действия. */
public record ApplicationCard(
        CreditApplication application,
        BorrowerProfile profile,
        List<DocumentSummary> documents,
        List<StatusHistory> history,
        List<String> allowedOperations) {}
