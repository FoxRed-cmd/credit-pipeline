package ru.vivt.creditpipeline.applications.usecase.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.port.in.ListApplicationsUseCase;
import ru.vivt.creditpipeline.applications.usecase.port.out.ApplicationRows;
import ru.vivt.creditpipeline.applications.usecase.port.out.BorrowerProfileRepository;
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
    private final BorrowerProfileRepository borrowerProfiles;

    public ListApplicationsService(
            CurrentUserQuery currentUserQuery,
            CreditApplicationRepository applications,
            ClientDirectory clients,
            BorrowerProfileRepository borrowerProfiles) {
        this.currentUserQuery = currentUserQuery;
        this.applications = applications;
        this.clients = clients;
        this.borrowerProfiles = borrowerProfiles;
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
            return emptyPage(safePage, safeSize);
        }

        // Поиск по фамилии резолвится в clients-api: заявки не читают чужую схему.
        List<Long> clientIds = null;
        if (!clientOnly && query.clientName() != null && !query.clientName().isBlank()) {
            clientIds = clients.findIdsByLastNameContaining(query.clientName());
            if (clientIds.isEmpty()) {
                return emptyPage(safePage, safeSize);
            }
        }

        ApplicationSearchCriteria criteria = new ApplicationSearchCriteria(
                clientId,
                clientOnly,
                !clientOnly,
                !clientOnly && !"all".equalsIgnoreCase(query.scope()),
                query.statuses(),
                startOfDay(query.createdFrom()),
                startOfNextDay(query.createdTo()),
                clientIds,
                query.mode(),
                safePage,
                safeSize,
                sort);
        ApplicationRows rows = applications.find(criteria);
        return enrichWithClientNames(rows);
    }

    /** Один пакетный запрос к клиентам и анкетам на страницу вместо запроса в каждой строке. */
    private ApplicationPage enrichWithClientNames(ApplicationRows rows) {
        List<Long> applicationIds =
                rows.content().stream().map(CreditApplication::id).toList();
        List<Long> clientIds = rows.content().stream()
                .map(CreditApplication::clientId)
                .distinct()
                .toList();
        Map<Long, ClientProfile> profiles = clients.findAllByIds(clientIds);
        Set<Long> withProfile = borrowerProfiles.findApplicationIdsWithProfile(applicationIds);
        List<ApplicationListItem> content = rows.content().stream()
                .map(application -> {
                    ClientProfile client = profiles.get(application.clientId());
                    return new ApplicationListItem(
                            application,
                            clientName(client),
                            withProfile.contains(application.id()),
                            client == null ? null : client.documentsVerifiedAt(),
                            client != null && client.documentsCurrent());
                })
                .toList();
        return new ApplicationPage(content, rows.page(), rows.size(), rows.totalElements(), rows.totalPages());
    }

    private static String clientName(ClientProfile client) {
        return client == null ? "" : client.fullName();
    }

    private static ApplicationPage emptyPage(int page, int size) {
        return new ApplicationPage(List.of(), page, size, 0, 0);
    }

    /** Границы периода — сутки UTC: контракт передаёт дату, а хранение идёт в UTC. */
    private static OffsetDateTime startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay().atOffset(ZoneOffset.UTC);
    }

    private static OffsetDateTime startOfNextDay(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);
    }

    private static SortOrder parseSort(String sort) {
        String[] parts = sort == null ? new String[0] : sort.split(",");
        String property = parts.length == 0 ? "createdAt" : parts[0].trim();
        property = switch (property) {
            case "createdAt", "updatedAt", "decidedAt", "amount", "status", "number" -> property;
            case "score" -> "currentScore";
            case "pdn" -> "currentPdn";
            default -> "createdAt";
        };
        boolean ascending = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim());
        return new SortOrder(property, ascending);
    }
}
