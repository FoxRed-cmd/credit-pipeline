package ru.vivt.creditpipeline.accounts.adapter.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.accounts.adapter.web.mapper.AdminUserWebMapper;
import ru.vivt.creditpipeline.accounts.usecase.command.UpdateUserCommand;
import ru.vivt.creditpipeline.accounts.usecase.port.in.ListUsers;
import ru.vivt.creditpipeline.accounts.usecase.port.in.UpdateUser;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUserPage;
import ru.vivt.creditpipeline.api.AdminUsersApi;
import ru.vivt.creditpipeline.api.model.AdminUsersListUsers200Response;
import ru.vivt.creditpipeline.api.model.UpdateUserRequest;
import ru.vivt.creditpipeline.api.model.UserListItemDto;

/** Админский справочник учётных записей: страница из Keycloak и PATCH роли/статуса. */
@RestController
public class AdminUsersController implements AdminUsersApi {

    private final ListUsers listUsers;
    private final UpdateUser updateUser;
    private final AdminUserWebMapper mapper;

    public AdminUsersController(ListUsers listUsers, UpdateUser updateUser, AdminUserWebMapper mapper) {
        this.listUsers = listUsers;
        this.updateUser = updateUser;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminUsersListUsers200Response> adminUsersListUsers(
            Integer page, Integer size, String search) {
        AdminUserPage result = listUsers.list(search, page == null ? 0 : page, size == null ? 20 : size);
        return ResponseEntity.ok(new AdminUsersListUsers200Response(
                result.content().stream().map(mapper::toDto).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()));
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserListItemDto> adminUsersUpdateUser(Long userId, UpdateUserRequest request) {
        UpdateUserCommand command = new UpdateUserCommand(request.getEnabled(), mapper.toRole(request.getRole()));
        return ResponseEntity.ok(mapper.toDto(updateUser.update(userId, command)));
    }
}
