package ru.vivt.creditpipeline.applications.usecase.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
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

@Service
@Transactional
public class GetApplicationCardService implements GetApplicationCardUseCase {

    private final CurrentUserQuery currentUserQuery;
    private final ApplicationAccessService access;
    private final ClientDirectory clients;
    private final BorrowerProfileRepository borrowerProfiles;
    private final StatusHistoryRepository history;
    private final ApplicationDocumentsView documents;

    public GetApplicationCardService(
            CurrentUserQuery currentUserQuery,
            ApplicationAccessService access,
            ClientDirectory clients,
            BorrowerProfileRepository borrowerProfiles,
            StatusHistoryRepository history,
            ApplicationDocumentsView documents) {
        this.currentUserQuery = currentUserQuery;
        this.access = access;
        this.clients = clients;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
        this.documents = documents;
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
        return new ApplicationCard(
                application,
                client,
                profile,
                documents.list(id),
                changes,
                allowedOperations(application, account.role(), profile != null));
    }

    private static List<String> allowedOperations(
            CreditApplication application, Role role, boolean hasBorrowerProfile) {
        if (role != Role.CLIENT) {
            return List.of();
        }
        List<String> operations = new ArrayList<>();
        ApplicationStatus status = application.status();
        if (status == ApplicationStatus.DRAFT) {
            operations.add("editProfile");
            if (hasBorrowerProfile) {
                operations.add("submit");
            }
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
