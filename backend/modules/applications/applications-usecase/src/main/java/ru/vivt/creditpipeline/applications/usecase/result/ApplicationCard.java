package ru.vivt.creditpipeline.applications.usecase.result;

import java.util.List;
import ru.vivt.creditpipeline.applications.api.model.DocumentSummary;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationSummary;

/** Карточка заявки: агрегат, клиент, анкета, договор, документы, история и доступные действия. */
public record ApplicationCard(
        CreditApplication application,
        ClientProfile client,
        BorrowerProfile profile,
        ContractSummary contract,
        List<DocumentSummary> documents,
        List<StatusHistory> history,
        IdentityVerificationSummary identityVerification,
        List<String> allowedOperations) {}
