package ru.vivt.creditpipeline.core.adapter.out.persistence.adapter;

import java.util.List;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.ApplicationStatusHistoryEntity;
import ru.vivt.creditpipeline.core.adapter.out.persistence.mapper.StatusHistoryPersistenceMapper;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.CreditApplicationJpaRepository;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.StatusHistoryJpaRepository;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.UserJpaRepository;
import ru.vivt.creditpipeline.core.application.port.out.StatusHistoryRepository;
import ru.vivt.creditpipeline.core.domain.model.StatusHistory;

@Component
public class StatusHistoryPersistenceAdapter implements StatusHistoryRepository {

    private final StatusHistoryJpaRepository repository;
    private final CreditApplicationJpaRepository applications;
    private final UserJpaRepository users;
    private final StatusHistoryPersistenceMapper mapper;

    public StatusHistoryPersistenceAdapter(
            StatusHistoryJpaRepository repository,
            CreditApplicationJpaRepository applications,
            UserJpaRepository users,
            StatusHistoryPersistenceMapper mapper) {
        this.repository = repository;
        this.applications = applications;
        this.users = users;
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
                history.changedByEmail() == null
                        ? null
                        : users.findByEmail(history.changedByEmail()).orElse(null),
                history.changedAt());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }
}
