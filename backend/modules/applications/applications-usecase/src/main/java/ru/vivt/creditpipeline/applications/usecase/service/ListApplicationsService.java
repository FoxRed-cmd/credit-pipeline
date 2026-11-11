package ru.vivt.creditpipeline.applications.usecase.service;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.port.in.ListApplicationsUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.ApplicationRows;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.applications.usecase.query.ListApplicationsQuery;
import ru.vivt.creditpipeline.applications.usecase.query.SortOrder;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationListItem;
import ru.vivt.creditpipeline.applications.usecase.result.ApplicationPage;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;

@Service
@Transactional
public class ListApplicationsService implements ListApplicationsUseCase {

    private static final int MAX_PAGE_SIZE = 100;

    private final CurrentUserQuery currentUserQuery;
    private final CreditApplicationRepository applications;
    private final ClientDirectory clients;

    public ListApplicationsService(
            CurrentUserQuery currentUserQuery, CreditApplicationRepository applications, ClientDirectory clients) {
        this.currentUserQuery = currentUserQuery;
        this.applications = applications;
        this.clients = clients;
    }

    @Override
    public ApplicationPage list(ListApplicationsQuery query) {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        int safePage = Math.max(query.page(), 0);
        int safeSize = Math.min(Math.max(query.size(), 1), MAX_PAGE_SIZE);
        SortOrder sort = parseSort(query.sort());
        boolean clientOnly = account.role() == Role.CLIENT;

        Long clientId = clientOnly ? clients.findClientIdByUserId(account.id()).orElse(null) : null;
        if (clientOnly && clientId == null) {
            return new ApplicationPage(List.of(), safePage, safeSize, 0, 0);
        }

        ApplicationSearchCriteria criteria = new ApplicationSearchCriteria(
                clientId,
                clientOnly,
                !clientOnly,
                account.role() == Role.OFFICER && !"all".equalsIgnoreCase(query.scope()),
                query.status(),
                safePage,
                safeSize,
                sort);
        ApplicationRows rows = applications.find(criteria);
        return enrichWithClientNames(rows);
    }

    /** Один пакетный запрос к клиентам на страницу вместо запроса в каждой строке. */
    private ApplicationPage enrichWithClientNames(ApplicationRows rows) {
        List<Long> clientIds = rows.content().stream()
                .map(CreditApplication::clientId)
                .distinct()
                .toList();
        Map<Long, ClientProfile> profiles = clients.findAllByIds(clientIds);
        List<ApplicationListItem> content = rows.content().stream()
                .map(application -> new ApplicationListItem(application, clientName(application, profiles)))
                .toList();
        return new ApplicationPage(content, rows.page(), rows.size(), rows.totalElements(), rows.totalPages());
    }

    private static String clientName(CreditApplication application, Map<Long, ClientProfile> profiles) {
        ClientProfile client = profiles.get(application.clientId());
        return client == null ? "" : client.fullName();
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
