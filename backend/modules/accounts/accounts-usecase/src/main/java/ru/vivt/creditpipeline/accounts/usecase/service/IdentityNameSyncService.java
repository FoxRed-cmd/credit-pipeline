package ru.vivt.creditpipeline.accounts.usecase.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.accounts.api.port.IdentityNameSync;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;

/**
 * Синхронизация имени с Keycloak по ADR 0021: канонично имя в базе, Keycloak догоняется.
 * Сбой Admin API только пишется в журнал — сохранение профиля и ответ {@code /me} остаются
 * успешными, попытка повторится при следующем сохранении или входе.
 */
@Service
public class IdentityNameSyncService implements IdentityNameSync {

    private static final Logger log = LoggerFactory.getLogger(IdentityNameSyncService.class);

    private final IdentityAdmin identities;

    public IdentityNameSyncService(IdentityAdmin identities) {
        this.identities = identities;
    }

    @Override
    public void sync(UUID keycloakId, String firstName, String lastName) {
        if (keycloakId == null || isBlank(firstName) || isBlank(lastName)) {
            return;
        }
        try {
            identities.updateNames(keycloakId, firstName.trim(), lastName.trim());
        } catch (RuntimeException exception) {
            log.warn(
                    "Не удалось синхронизировать имя пользователя {} в Keycloak; профиль остаётся каноничным",
                    keycloakId,
                    exception);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
