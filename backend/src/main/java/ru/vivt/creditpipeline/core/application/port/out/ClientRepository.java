package ru.vivt.creditpipeline.core.application.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.core.domain.model.Client;

/** Исходящий порт профилей клиентов. */
public interface ClientRepository {

    Optional<Client> findByUserId(Long userId);

    Optional<Client> findByPassport(String series, String number);

    Client save(Client client, Long userId);
}
