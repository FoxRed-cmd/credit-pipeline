package ru.vivt.creditpipeline.core.internal.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vivt.creditpipeline.core.internal.entity.ClientEntity;

public interface ClientRepository extends JpaRepository<ClientEntity, Long> {

    Optional<ClientEntity> findByUserId(Long userId);

    Optional<ClientEntity> findByPassportSeriesAndPassportNumber(String passportSeries, String passportNumber);
}
