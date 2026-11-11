package ru.vivt.creditpipeline.applications.usecase.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;

/** Исходящий порт анкет заёмщика. */
public interface BorrowerProfileRepository {

    Optional<BorrowerProfile> findByApplicationId(long applicationId);

    BorrowerProfile save(BorrowerProfile profile);
}
