package ru.vivt.creditpipeline.clients.adapter.persistence.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.clients.adapter.persistence.entity.ClientEntity;

public interface ClientJpaRepository extends JpaRepository<ClientEntity, Long> {

    Optional<ClientEntity> findByUserId(Long userId);

    Optional<ClientEntity> findByPassportSeriesAndPassportNumber(String passportSeries, String passportNumber);

    List<ClientEntity> findAllByIdIn(Collection<Long> ids);

    List<ClientEntity> findByLastNameContainingIgnoreCase(String fragment);
}
