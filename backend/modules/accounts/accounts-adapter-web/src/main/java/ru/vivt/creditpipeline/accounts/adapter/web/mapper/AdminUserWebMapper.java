package ru.vivt.creditpipeline.accounts.adapter.web.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUser;
import ru.vivt.creditpipeline.api.model.UserListItemDto;

/** Переводит строку админского справочника в сгенерированный контракт. */
@Component
public class AdminUserWebMapper {

    public UserListItemDto toDto(AdminUser user) {
        UserListItemDto dto = new UserListItemDto(
                user.id(),
                user.email(),
                switch (user.role()) {
                    case CLIENT -> ru.vivt.creditpipeline.api.model.Role.CLIENT;
                    case OFFICER -> ru.vivt.creditpipeline.api.model.Role.OFFICER;
                    case ADMIN -> ru.vivt.creditpipeline.api.model.Role.ADMIN;
                },
                user.enabled(),
                user.createdAt());
        dto.setFullName(user.fullName());
        return dto;
    }

    public Role toRole(ru.vivt.creditpipeline.api.model.Role role) {
        return role == null ? null : Role.valueOf(role.name());
    }
}
