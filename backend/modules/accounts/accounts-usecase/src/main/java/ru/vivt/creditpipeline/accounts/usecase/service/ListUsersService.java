package ru.vivt.creditpipeline.accounts.usecase.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.usecase.port.in.ListUsers;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUser;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUserPage;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUserPage;

/**
 * Справочник админки: страница и поиск идут в Keycloak, потому что роль и признак
 * «включена» живут только там. Локальная строка {@code accounts.users} — лишь профиль
 * с идентификатором для ссылок; её создаём лениво по времени создания в Keycloak.
 */
@Service
@Transactional
public class ListUsersService implements ListUsers {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository users;
    private final IdentityAdmin identityAdmin;

    public ListUsersService(UserRepository users, IdentityAdmin identityAdmin) {
        this.users = users;
        this.identityAdmin = identityAdmin;
    }

    @Override
    public AdminUserPage list(String search, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String query = search == null ? "" : search.trim();

        IdentityUserPage remote = identityAdmin.findUsers(query, safePage, safeSize);
        List<AdminUser> content =
                remote.content().stream().map(this::toAdminUser).toList();
        long total = remote.totalElements();
        int totalPages = total == 0 ? 0 : (int) ((total + safeSize - 1) / safeSize);
        return new AdminUserPage(content, safePage, safeSize, total, totalPages);
    }

    private AdminUser toAdminUser(IdentityUser remote) {
        User local = users.findByKeycloakId(remote.id())
                .orElseGet(() -> users.insertIfAbsent(remote.id(), emailOf(remote), remote.createdAt()));
        return new AdminUser(
                local.id(), local.email(), remote.role(), remote.enabled(), remote.fullName(), remote.createdAt());
    }

    private static String emailOf(IdentityUser remote) {
        return remote.email() == null || remote.email().isBlank() ? remote.username() : remote.email();
    }
}
