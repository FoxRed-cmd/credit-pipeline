package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentPackage;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentsView;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.domain.service.ApplicationDocumentPolicy;
import ru.vivt.creditpipeline.applications.usecase.port.in.GetApplicationCardUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationCard;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.decision.api.model.ContractSummary;
import ru.vivt.creditpipeline.decision.api.model.DecisionSummary;
import ru.vivt.creditpipeline.decision.api.port.ContractQuery;
import ru.vivt.creditpipeline.decision.api.port.DecisionQuery;
import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationSummary;
import ru.vivt.creditpipeline.identity.api.port.IdentityVerificationQuery;
import ru.vivt.creditpipeline.scoring.api.model.ScoringRunView;
import ru.vivt.creditpipeline.scoring.api.port.ScoringRunsView;

@Service
@Transactional
public class GetApplicationCardService implements GetApplicationCardUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final ClientDirectory clients;
    private final BorrowerProfileRepository borrowerProfiles;
    private final StatusHistoryRepository history;
    private final ApplicationDocumentsView documents;
    private final ApplicationDocumentPackage documentPackage;
    private final IdentityVerificationQuery identityVerifications;
    private final ContractQuery contracts;
    private final ScoringRunsView scoringRuns;
    private final DecisionQuery decisions;
    private final Clock clock;

    public GetApplicationCardService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            ClientDirectory clients,
            BorrowerProfileRepository borrowerProfiles,
            StatusHistoryRepository history,
            ApplicationDocumentsView documents,
            ApplicationDocumentPackage documentPackage,
            IdentityVerificationQuery identityVerifications,
            ContractQuery contracts,
            ScoringRunsView scoringRuns,
            DecisionQuery decisions,
            Clock clock) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.clients = clients;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
        this.documents = documents;
        this.documentPackage = documentPackage;
        this.identityVerifications = identityVerifications;
        this.contracts = contracts;
        this.scoringRuns = scoringRuns;
        this.decisions = decisions;
        this.clock = clock;
    }

    @Override
    public ApplicationCard get(long id) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        CreditApplication application = access.requireVisible(id, account);
        ClientProfile client = clients.findById(application.clientId())
                .orElseThrow(() -> new IllegalStateException(
                        "У заявки %d нет клиента %d".formatted(application.id(), application.clientId())));
        BorrowerProfile profile = borrowerProfiles.findByApplicationId(id).orElse(null);
        List<StatusHistory> changes = history.findByApplicationId(id);
        OffsetDateTime now = OffsetDateTime.now(clock);
        IdentityVerificationSummary identityVerification =
                identityVerifications.findLastConfirmed(id).orElse(null);
        boolean identityValid = identityVerifications.hasValidVerification(id, now.toInstant());
        ContractSummary contract = contracts.findByApplicationId(id).orElse(null);
        boolean staff = account.role() != Role.CLIENT;
        ScoringRunView latestScoring = staff ? scoringRuns.findLatest(id).orElse(null) : null;
        DecisionSummary decision = decisions.findLatest(id).orElse(null);
        boolean packageComplete = documentPackage.missingTypes(id).isEmpty();
        return new ApplicationCard(
                application,
                client,
                profile,
                contract,
                latestScoring,
                decision,
                documents.list(id),
                changes,
                identityVerification,
                allowedOperations(
                        application,
                        account.role(),
                        profile != null,
                        packageComplete,
                        identityValid,
                        contract != null,
                        now));
    }

    private static List<String> allowedOperations(
            CreditApplication application,
            Role role,
            boolean hasBorrowerProfile,
            boolean packageComplete,
            boolean identityValid,
            boolean hasContract,
            OffsetDateTime now) {
        List<String> operations = new ArrayList<>();
        ApplicationStatus status = application.status();
        if (hasContract) {
            operations.add("downloadContract");
        }
        if (role != Role.CLIENT) {
            // Очередь исключений: специалист разбирает заявку только в UNDER_REVIEW,
            // аварийная выдача — единственное действие после подписи.
            if (role == Role.OFFICER && status == ApplicationStatus.UNDER_REVIEW) {
                operations.add("requestDocuments");
                operations.add("scoring");
                operations.add("decision");
            }
            if (status == ApplicationStatus.CONTRACT_SIGNED) {
                operations.add("issue");
            }
            return List.copyOf(operations);
        }
        if (status == ApplicationStatus.DRAFT) {
            operations.add("editProfile");
            // «Отправить» появляется только с полным пакетом: документы собираются до отправки.
            if (hasBorrowerProfile && packageComplete) {
                operations.add("submit");
            }
        }
        if (status == ApplicationStatus.APPROVED
                && application.approvalExpiresAt() != null
                && application.approvalExpiresAt().isAfter(now)) {
            operations.add(identityValid ? "sign" : "verifyIdentity");
            operations.add("decline");
        }
        if (ApplicationDocumentPolicy.canUpload(status)) {
            operations.add("uploadDocuments");
        }
        if (ApplicationDocumentPolicy.canDelete(status)) {
            operations.add("deleteDocument");
        }
        return List.copyOf(operations);
    }
}
