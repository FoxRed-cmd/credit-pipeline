package ru.vivt.creditpipeline.core.application.result;

import java.util.List;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;

/** Карточка заявки: агрегат, анкета, история и доступные действия. */
public record ApplicationCard(
        CreditApplication application,
        BorrowerProfile profile,
        List<StatusHistory> history,
        List<String> allowedOperations) {}
