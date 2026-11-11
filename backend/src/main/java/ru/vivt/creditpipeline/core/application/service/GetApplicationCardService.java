package ru.vivt.creditpipeline.core.application.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    private final CurrentUserService currentUserService;
    private final ApplicationAccessService access;
    private final BorrowerProfileRepository borrowerProfiles;
    private final StatusHistoryRepository history;

    public GetApplicationCardService(
            CurrentUserService currentUserService,
            ApplicationAccessService access,
            BorrowerProfileRepository borrowerProfiles,
            StatusHistoryRepository history) {
        this.currentUserService = currentUserService;
        this.access = access;
        this.borrowerProfiles = borrowerProfiles;
        this.history = history;
    }

    @Override
    public ApplicationCard get(long id) {
        CurrentUser account = currentUserService.requireCurrentUser();
        CreditApplication application = access.requireVisible(id, account);
        BorrowerProfile profile = borrowerProfiles.findByApplicationId(id).orElse(null);
        List<StatusHistory> changes = history.findByApplicationId(id);
        return new ApplicationCard(
                application, profile, changes, allowedOperations(application, account.role(), profile != null));
    }

    private static List<String> allowedOperations(
            CreditApplication application, Role role, boolean hasBorrowerProfile) {
        if (role != Role.CLIENT || application.status() != ApplicationStatus.DRAFT) {
            return List.of();
        }
        List<String> operations = new ArrayList<>();
        operations.add("editProfile");
        if (hasBorrowerProfile) {
            operations.add("submit");
        }
        return List.copyOf(operations);
    }
}
