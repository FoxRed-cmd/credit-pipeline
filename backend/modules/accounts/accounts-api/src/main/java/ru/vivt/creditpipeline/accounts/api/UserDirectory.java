package ru.vivt.creditpipeline.accounts.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Справочник учётных записей для соседних модулей; пакетные выборки обязательны. */
public interface UserDirectory {

    Optional<UserSummary> findById(Long id);

    Map<Long, UserSummary> findAllByIds(Collection<Long> ids);
}
