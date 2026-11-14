package ru.vivt.creditpipeline.accounts.usecase.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.error.AccountNotFoundException;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.domain.model.User;
import ru.vivt.creditpipeline.accounts.usecase.command.UpdateUserCommand;
import ru.vivt.creditpipeline.accounts.usecase.port.in.UpdateUser;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.AdminUser;
import ru.vivt.creditpipeline.accounts.usecase.result.IdentityUser;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

/**
 * Изменение учётной записи администратором. Роль и {@code enabled} меняются в Keycloak;
 * локальный профиль остаётся прежним. Выданные access-токены живут до 15 минут, поэтому
 * новая роль начинает действовать не позже этого срока — принудительный logout не нужен.
 */
@Service
@Transactional
public class UpdateUserService implements UpdateUser {

    private final UserRepository users;
    private final IdentityAdmin identityAdmin;
    private final CurrentUserQuery currentUserQuery;
    private final AuditRecorder audit;

    public UpdateUserService(
            UserRepository users, IdentityAdmin identityAdmin, CurrentUserQuery currentUserQuery, AuditRecorder audit) {
        this.users = users;
        this.identityAdmin = identityAdmin;
        this.currentUserQuery = currentUserQuery;
        this.audit = audit;
    }

    @Override
    public AdminUser update(long userId, UpdateUserCommand command) {
        if (command.empty()) {
            throw new FieldValidationException(Map.of("enabled", "Укажите enabled и/или role"));
        }
        CurrentUser admin = currentUserQuery.requireCurrentUser();
        User local = users.findById(userId).orElseThrow(AccountNotFoundException::new);
        IdentityUser remote = identityAdmin.findById(local.keycloakId()).orElseThrow(AccountNotFoundException::new);
        if (remote.serviceAccount()) {
            throw new ForbiddenOperationException("Служебная учётная запись Keycloak не редактируется из админки");
        }

        boolean roleChanged = command.role() != null && command.role() != remote.role();
        boolean enabledChanged = command.enabled() != null && command.enabled() != remote.enabled();
        try {
            if (roleChanged) {
                identityAdmin.assignRole(local.keycloakId(), command.role());
            }
            if (enabledChanged) {
                identityAdmin.setEnabled(local.keycloakId(), command.enabled());
            }
        } catch (RuntimeException failure) {
            compensate(local.keycloakId(), remote, roleChanged, enabledChanged, failure);
            throw failure;
        }

        audit.record(new AuditEntry(admin.id(), AuditAction.UPDATE, "User", local.id(), changes(command)));
        return new AdminUser(
                local.id(),
                local.email(),
                command.role() == null ? remote.role() : command.role(),
                command.enabled() == null ? remote.enabled() : command.enabled(),
                remote.fullName(),
                remote.createdAt());
    }

    /**
     * Keycloak не участвует в транзакции БД, поэтому частичное изменение откатываем
     * компенсирующими вызовами: лучше вернуть прежнее состояние, чем оставить учётку
     * без роли или с половиной изменения.
     */
    private void compensate(
            UUID keycloakId,
            IdentityUser remote,
            boolean roleChanged,
            boolean enabledChanged,
            RuntimeException failure) {
        if (roleChanged) {
            try {
                identityAdmin.assignRole(keycloakId, remote.role());
            } catch (RuntimeException rollbackFailure) {
                suppress(failure, rollbackFailure);
            }
        }
        if (enabledChanged) {
            try {
                identityAdmin.setEnabled(keycloakId, remote.enabled());
            } catch (RuntimeException rollbackFailure) {
                suppress(failure, rollbackFailure);
            }
        }
    }

    private static void suppress(RuntimeException failure, RuntimeException rollbackFailure) {
        if (rollbackFailure != failure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private static Map<String, Object> changes(UpdateUserCommand command) {
        Map<String, Object> details = new LinkedHashMap<>();
        if (command.enabled() != null) {
            details.put("enabled", command.enabled());
        }
        if (command.role() != null) {
            details.put("role", command.role().name());
        }
        return details;
    }
}
