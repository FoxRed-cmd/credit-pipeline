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

    Client save(Client client);
}
