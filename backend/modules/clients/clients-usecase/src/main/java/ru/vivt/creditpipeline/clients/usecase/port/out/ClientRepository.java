package ru.vivt.creditpipeline.clients.usecase.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import ru.vivt.creditpipeline.clients.domain.model.Client;

/** Исходящий порт профилей клиентов. */
public interface ClientRepository {

    Optional<Client> findByUserId(Long userId);

    Optional<Client> findById(Long clientId);

    Optional<Client> findByPassport(String series, String number);

    List<Client> findAllByIds(Collection<Long> clientIds);

    /** Клиенты, фамилия которых содержит фрагмент без учёта регистра; для поиска в реестре. */
    List<Client> findByLastNameContaining(String fragment);

    Client save(Client client);
}
