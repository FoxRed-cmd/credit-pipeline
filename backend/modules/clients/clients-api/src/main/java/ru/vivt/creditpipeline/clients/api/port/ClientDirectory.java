package ru.vivt.creditpipeline.clients.api.port;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;

/** Справочник клиентов для соседних модулей; пакетные выборки обязательны. */
public interface ClientDirectory {

    Optional<ClientProfile> findByUserId(Long userId);

    Optional<ClientProfile> findById(Long clientId);

    Map<Long, ClientProfile> findAllByIds(Collection<Long> clientIds);

    /** Идентификаторы клиентов, фамилия которых содержит фрагмент без учёта регистра. */
    List<Long> findIdsByLastNameContaining(String fragment);

    Optional<Long> findClientIdByUserId(Long userId);
}
