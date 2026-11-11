package ru.vivt.creditpipeline.core.adapter.out.persistence.adapter;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.core.adapter.out.persistence.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.core.adapter.out.persistence.mapper.CreditApplicationPersistenceMapper;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.ClientJpaRepository;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.CreditApplicationJpaRepository;
import ru.vivt.creditpipeline.core.application.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.core.application.query.ApplicationSearchCriteria;
import ru.vivt.creditpipeline.core.application.result.ApplicationPage;
import ru.vivt.creditpipeline.core.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.core.domain.model.CreditApplication;

@Component
public class CreditApplicationPersistenceAdapter implements CreditApplicationRepository {

    private static final List<ApplicationStatus> EXCEPTIONS =
            List.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_DOCUMENTS);

    private final CreditApplicationJpaRepository repository;
    private final ClientJpaRepository clients;
    private final CreditApplicationPersistenceMapper mapper;

    public CreditApplicationPersistenceAdapter(
            CreditApplicationJpaRepository repository,
            ClientJpaRepository clients,
            CreditApplicationPersistenceMapper mapper) {
        this.repository = repository;
        this.clients = clients;
        this.mapper = mapper;
    }

    @Override
    public Optional<CreditApplication> findById(long id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public CreditApplication save(CreditApplication application) {
        CreditApplicationEntity entity;
        if (application.id() == null) {
            entity = new CreditApplicationEntity(
                    application.number(),
                    clients.getReferenceById(application.client().id()),
                    application.amount(),
                    application.termMonths(),
                    application.purpose(),
                    application.status(),
                    application.createdAt());
        } else {
            entity = repository.findById(application.id()).orElseThrow();
            entity.updateTerms(
                    application.amount(), application.termMonths(), application.purpose(), application.updatedAt());
            if (entity.getStatus() != application.status()) {
                entity.changeStatus(application.status(), application.updatedAt());
            }
        }
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public ApplicationPage find(ApplicationSearchCriteria criteria) {
        Specification<CreditApplicationEntity> spec = (root, query, builder) -> builder.conjunction();
        if (criteria.clientOnly()) {
            spec = spec.and((root, query, builder) ->
                    builder.equal(root.join("client").join("user").get("id"), criteria.clientUserId()));
        }
        if (criteria.excludeDraft()) {
            spec = spec.and((root, query, builder) -> builder.notEqual(root.get("status"), ApplicationStatus.DRAFT));
        }
        if (criteria.onlyExceptions()) {
            spec = spec.and((root, query, builder) -> root.get("status").in(EXCEPTIONS));
        }
        if (criteria.status() != null) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("status"), criteria.status()));
        }

        Sort.Direction direction = criteria.sort().ascending() ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(
                criteria.page(),
                criteria.size(),
                Sort.by(direction, criteria.sort().property()));
        Page<CreditApplicationEntity> result = repository.findAll(spec, pageable);
        List<CreditApplication> content =
                result.getContent().stream().map(mapper::toDomain).toList();
        return new ApplicationPage(
                content, criteria.page(), criteria.size(), result.getTotalElements(), result.getTotalPages());
    }
}
