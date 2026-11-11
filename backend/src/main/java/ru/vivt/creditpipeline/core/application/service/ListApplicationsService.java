package ru.vivt.creditpipeline.core.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.core.application.port.in.ListApplicationsUseCase;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.core.application.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.core.application.query.SortOrder;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.domain.model.Role;

@Service
@Transactional
public class ListApplicationsService implements ListApplicationsUseCase {

    private static final int MAX_PAGE_SIZE = 100;

    private final CurrentUserService currentUserService;
    private final CreditApplicationRepository applications;

    public ListApplicationsService(CurrentUserService currentUserService, CreditApplicationRepository applications) {
        this.currentUserService = currentUserService;
        this.applications = applications;
    }

    @Override
    public ApplicationPage list(ListApplicationsQuery query) {
        CurrentUser account = currentUserService.requireCurrentUser();
        int safePage = Math.max(query.page(), 0);
        int safeSize = Math.min(Math.max(query.size(), 1), MAX_PAGE_SIZE);
        SortOrder sort = parseSort(query.sort());

        ApplicationSearchCriteria criteria = new ApplicationSearchCriteria(
                account.id(),
                account.role() == Role.CLIENT,
                account.role() != Role.CLIENT,
                account.role() == Role.OFFICER && !"all".equalsIgnoreCase(query.scope()),
                query.status(),
                safePage,
                safeSize,
                sort.property(),
                sort.ascending());
        return applications.find(criteria);
    }

    private static SortOrder parseSort(String sort) {
        String[] parts = sort == null ? new String[0] : sort.split(",");
        String property = parts.length == 0 ? "createdAt" : parts[0].trim();
        property = switch (property) {
            case "createdAt", "updatedAt", "decidedAt", "amount", "status", "number" -> property;
            default -> "createdAt";
        };
        boolean ascending = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        return new SortOrder(property, ascending);
    }
}
