package ru.vivt.creditpipeline.accounts.adapter.web.mapper;

import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.domain.model.Employee;
import ru.vivt.creditpipeline.accounts.usecase.result.AccountView;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.api.model.EmployeeProfileDto;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;

/**
 * Собирает {@code /me} из учётной записи, профиля сотрудника и (для клиента) профиля
 * из {@code clients-api}. Логика композиции живёт здесь, чтобы use case учёток не зависел
 * от модуля клиентов.
 */
@Component
public class MeWebMapper {

    public MeDto toMeDto(AccountView view, ClientProfile client) {
        CurrentUser user = view.user();
        MeDto dto = new MeDto(user.email(), apiRole(user.role()));
        dto.setId(user.id());
        if (client != null) {
            dto.setClientProfile(toClientProfileDto(client));
        }
        if (view.employee() != null) {
            dto.setEmployeeProfile(toEmployeeProfileDto(view.employee()));
        }
        return dto;
    }

    public ClientProfileDto toClientProfileDto(ClientProfile client) {
        ClientProfileDto dto = new ClientProfileDto(
                client.lastName(),
                client.firstName(),
                client.birthDate(),
                client.phone(),
                client.passportSeries(),
                client.passportNumber());
        dto.setMiddleName(client.middleName());
        dto.setDocumentsVerifiedAt(client.documentsVerifiedAt());
        dto.setDocumentsChangedAt(client.documentsChangedAt());
        dto.setDocumentsCurrent(client.documentsCurrent());
        dto.setProfileLockedAt(client.profileLockedAt());
        return dto;
    }

    public EmployeeProfileDto toEmployeeProfileDto(Employee employee) {
        EmployeeProfileDto dto = new EmployeeProfileDto(employee.lastName(), employee.firstName(), employee.position());
        dto.setMiddleName(employee.middleName());
        return dto;
    }

    private static ru.vivt.creditpipeline.api.model.Role apiRole(Role role) {
        return ru.vivt.creditpipeline.api.model.Role.valueOf(role.name());
    }
}
