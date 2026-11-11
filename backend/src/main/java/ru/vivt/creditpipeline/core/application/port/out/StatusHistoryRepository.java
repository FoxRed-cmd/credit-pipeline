package ru.vivt.creditpipeline.core.application.port.out;

import java.util.List;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;

/** Исходящий порт истории статусов. */
public interface StatusHistoryRepository {

    List<StatusHistory> findByApplicationId(long applicationId);

    StatusHistory append(StatusHistory history);
}
