package ru.vivt.creditpipeline.core.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.core.entity.ClientEntity;

public interface ClientRepository extends JpaRepository<ClientEntity, Long> {

    Optional<ClientEntity> findByUserId(Long userId);

    Optional<ClientEntity> findByPassportSeriesAndPassportNumber(String passportSeries, String passportNumber);
}
