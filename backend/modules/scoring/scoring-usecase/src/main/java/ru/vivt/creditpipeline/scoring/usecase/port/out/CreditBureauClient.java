package ru.vivt.creditpipeline.scoring.usecase.port.out;

import ru.vivt.creditpipeline.scoring.domain.model.BureauReport;

/** Внешняя интеграция с бюро кредитных историй. В курсовой — детерминированный мок. */
public interface CreditBureauClient {

    BureauReport fetch(long clientId);
}
