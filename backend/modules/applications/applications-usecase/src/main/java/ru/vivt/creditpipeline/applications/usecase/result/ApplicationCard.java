package ru.vivt.creditpipeline.applications.usecase.result;

import java.util.List;
import ru.vivt.creditpipeline.applications.api.model.DocumentSummary;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationSummary;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;

/**
 * Карточка заявки: агрегат, клиент, анкета, договор, последний скоринг, решение, документы,
 * история и доступные действия. Скоринг заполнен только для сотрудника (спека 03 §3.2).
 */
public record ApplicationCard(
        CreditApplication application,
        ClientProfile client,
        BorrowerProfile profile,
        ContractSummary contract,
        ScoringRunView latestScoring,
        DecisionSummary decision,
        List<DocumentSummary> documents,
        List<StatusHistory> history,
        IdentityVerificationSummary identityVerification,
        List<String> allowedOperations) {}
