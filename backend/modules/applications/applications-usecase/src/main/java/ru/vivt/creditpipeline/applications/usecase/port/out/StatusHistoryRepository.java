package ru.vivt.creditpipeline.applications.usecase.port.out;

import java.util.List;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;

/** Исходящий порт истории статусов. */
public interface StatusHistoryRepository {

    List<StatusHistory> findByApplicationId(long applicationId);

    StatusHistory append(StatusHistory history);
}
