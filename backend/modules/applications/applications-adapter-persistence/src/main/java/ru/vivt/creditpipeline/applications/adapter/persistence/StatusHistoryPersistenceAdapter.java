package ru.vivt.creditpipeline.applications.adapter.persistence;

import java.util.List;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.ApplicationStatusHistoryEntity;
import ru.vivt.creditpipeline.applications.adapter.persistence.mapper.StatusHistoryPersistenceMapper;
import ru.vivt.creditpipeline.applications.adapter.persistence.repository.CreditApplicationJpaRepository;
import ru.vivt.creditpipeline.applications.adapter.persistence.repository.StatusHistoryJpaRepository;
import ru.vivt.creditpipeline.applications.domain.model.StatusHistory;
import ru.vivt.creditpipeline.applications.usecase.port.out.StatusHistoryRepository;

@Component
class StatusHistoryPersistenceAdapter implements StatusHistoryRepository {

    private final StatusHistoryJpaRepository repository;
    private final CreditApplicationJpaRepository applications;
    private final StatusHistoryPersistenceMapper mapper;

    StatusHistoryPersistenceAdapter(
            StatusHistoryJpaRepository repository,
            CreditApplicationJpaRepository applications,
            StatusHistoryPersistenceMapper mapper) {
        this.repository = repository;
        this.applications = applications;
        this.mapper = mapper;
    }

    @Override
    public List<StatusHistory> findByApplicationId(long applicationId) {
        return repository.findByApplicationIdOrderByChangedAtAscIdAsc(applicationId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public StatusHistory append(StatusHistory history) {
        ApplicationStatusHistoryEntity entity = new ApplicationStatusHistoryEntity(
                applications.getReferenceById(history.applicationId()),
                history.from(),
                history.to(),
                history.event(),
                history.comment(),
                history.changedByUserId(),
                history.changedByEmail(),
                history.changedAt());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }
}
