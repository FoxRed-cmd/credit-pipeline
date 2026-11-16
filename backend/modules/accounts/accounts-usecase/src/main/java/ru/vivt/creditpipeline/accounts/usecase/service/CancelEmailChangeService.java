package ru.vivt.creditpipeline.accounts.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.usecase.port.in.CancelEmailChange;
import ru.vivt.creditpipeline.accounts.usecase.port.out.PendingEmailChangeRepository;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

/**
 * Отмена ожидающей смены почты: неподтверждённая ссылка перестаёт действовать. Сценарий
 * идемпотентен — повторная отмена ничего не ломает.
 */
@Service
@Transactional
public class CancelEmailChangeService implements CancelEmailChange {

    private final CurrentUserQuery currentUserQuery;
    private final PendingEmailChangeRepository pendingChanges;

    public CancelEmailChangeService(CurrentUserQuery currentUserQuery, PendingEmailChangeRepository pendingChanges) {
        this.currentUserQuery = currentUserQuery;
        this.pendingChanges = pendingChanges;
    }

    @Override
    public void cancel() {
        CurrentUser user = currentUserQuery.requireCurrentUser();
        if (user.role() != Role.CLIENT) {
            throw new ForbiddenOperationException("Смена почты доступна только клиенту");
        }
        pendingChanges.deleteActiveByUserId(user.id());
    }
}
