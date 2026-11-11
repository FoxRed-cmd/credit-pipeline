package ru.vivt.creditpipeline.clients.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Справочник клиентов для соседних модулей; пакетные выборки обязательны. */
public interface ClientDirectory {

    Optional<ClientProfile> findByUserId(Long userId);

    Optional<ClientProfile> findById(Long clientId);

    Map<Long, ClientProfile> findAllByIds(Collection<Long> clientIds);

    Optional<Long> findClientIdByUserId(Long userId);
}
