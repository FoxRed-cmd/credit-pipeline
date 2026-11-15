package ru.vivt.creditpipeline.applications.usecase.port.out;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;

/** Исходящий порт анкет заёмщика. */
public interface BorrowerProfileRepository {

    Optional<BorrowerProfile> findByApplicationId(long applicationId);

    /** Пакетная проверка наличия анкеты для реестра: один запрос на страницу. */
    Set<Long> findApplicationIdsWithProfile(Collection<Long> applicationIds);

    BorrowerProfile save(BorrowerProfile profile);
}
