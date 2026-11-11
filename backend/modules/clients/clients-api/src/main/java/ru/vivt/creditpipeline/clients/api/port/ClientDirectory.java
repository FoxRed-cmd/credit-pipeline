package ru.vivt.creditpipeline.clients.api.port;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;

/** Справочник клиентов для соседних модулей; пакетные выборки обязательны. */
public interface ClientDirectory {

    Optional<ClientProfile> findByUserId(Long userId);

    Optional<ClientProfile> findById(Long clientId);

    Map<Long, ClientProfile> findAllByIds(Collection<Long> clientIds);

    Optional<Long> findClientIdByUserId(Long userId);
}
