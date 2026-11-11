package ru.vivt.creditpipeline.core.application.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.applications.api.ApplicationDocumentsView;
import ru.vivt.creditpipeline.core.application.port.in.GetApplicationCardUseCase;
import ru.vivt.creditpipeline.core.application.port.out.BorrowerProfileRepository;
import ru.vivt.creditpipeline.core.application.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.core.application.result.ApplicationCard;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;
import ru.vivt.creditpipeline.core.domain.model.Role;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;

@Service
@Transactional
public class GetApplicationCardService implements GetApplicationCardUseCase {

    private static final List<ApplicationStatus> UPLOAD_STATUSES = List.of(
            ApplicationStatus.DRAFT,
            ApplicationStatus.SUBMITTED,
            ApplicationStatus.DOCUMENT_CHECK,
            ApplicationStatus.NEEDS_DOCUMENTS,
            ApplicationStatus.UNDER_REVIEW);

    private static final List<ApplicationStatus> DELETE_STATUSES =
            List.of(ApplicationStatus.DRAFT, ApplicationStatus.NEEDS_DOCUMENTS);

    private final CurrentUserService currentUserService;
    private final ApplicationAccessService access;
    private final BorrowerProfileRepository borrowerProfiles;
    private final StatusHistoryRepository history;
    private final ApplicationDocumentsView documents;

    public GetApplicationCardService(
            CurrentUserService currentUserService,
            ApplicationAccessService access,
            BorrowerProfileRepository borrowerProfiles,
            StatusHistoryRepository history,
            ApplicationDocumentsView documents) {
        this.currentUserService = currentUserService;
        this.access = access;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
        this.documents = documents;
    }

    @Override
    public ApplicationCard get(long id) {
        CurrentUser account = currentUserService.requireCurrentUser();
        CreditApplication application = access.requireVisible(id, account);
        BorrowerProfile profile = borrowerProfiles.findByApplicationId(id).orElse(null);
        List<StatusHistory> changes = history.findByApplicationId(id);
        return new ApplicationCard(
                application,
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
        if (UPLOAD_STATUSES.contains(status)) {
            operations.add("uploadDocuments");
        }
        if (DELETE_STATUSES.contains(status)) {
            operations.add("deleteDocument");
        }
        return List.copyOf(operations);
    }
}
