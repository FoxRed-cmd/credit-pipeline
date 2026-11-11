package ru.vivt.creditpipeline.clients.adapter.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientJpaRepository extends JpaRepository<ClientEntity, Long> {

    Optional<ClientEntity> findByUserId(Long userId);

    Optional<ClientEntity> findByPassportSeriesAndPassportNumber(String passportSeries, String passportNumber);

    List<ClientEntity> findAllByIdIn(Collection<Long> ids);
}
