package ru.vivt.creditpipeline.accounts.api.port;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import ru.vivt.creditpipeline.accounts.api.model.UserSummary;

/** Справочник учётных записей для соседних модулей; пакетные выборки обязательны. */
public interface UserDirectory {

    Optional<UserSummary> findById(Long id);

    Optional<UserSummary> findByEmail(String email);

    Map<Long, UserSummary> findAllByIds(Collection<Long> ids);
}
