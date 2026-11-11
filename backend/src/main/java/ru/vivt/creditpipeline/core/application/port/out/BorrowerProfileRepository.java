package ru.vivt.creditpipeline.core.application.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.core.domain.model.BorrowerProfile;

/** Исходящий порт анкет заёмщика. */
public interface BorrowerProfileRepository {

    Optional<BorrowerProfile> findByApplicationId(long applicationId);

    BorrowerProfile save(BorrowerProfile profile);
}
