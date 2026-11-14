package ru.vivt.creditpipeline.applications.adapter.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.CreditApplicationEntity;
import ru.vivt.creditpipeline.applications.adapter.persistence.mapper.CreditApplicationPersistenceMapper;
import ru.vivt.creditpipeline.applications.adapter.persistence.repository.CreditApplicationJpaRepository;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;
import ru.vivt.creditpipeline.applications.domain.model.CreditApplication;
import ru.vivt.creditpipeline.applications.usecase.port.out.ApplicationRows;
import ru.vivt.creditpipeline.applications.usecase.port.out.CreditApplicationRepository;
import ru.vivt.creditpipeline.applications.usecase.query.ApplicationSearchCriteria;

/**
 * JPA-реализация реестра заявок. Фильтр по клиенту — равенство {@code clientId}, без join
 * к схемам clients/accounts: идентификатор резолвится в use case через {@code clients-api}.
 */
@Component
class CreditApplicationPersistenceAdapter implements CreditApplicationRepository {

    private static final List<ApplicationStatus> EXCEPTIONS =
            List.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_DOCUMENTS);

    private final CreditApplicationJpaRepository repository;
    private final CreditApplicationPersistenceMapper mapper;

    CreditApplicationPersistenceAdapter(
            CreditApplicationJpaRepository repository, CreditApplicationPersistenceMapper mapper) {
        this.repository = repository;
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
                    application.clientId(),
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
                entity.changeStatus(application.status(), application.approvalExpiresAt(), application.updatedAt());
            }
            if (!Objects.equals(entity.getCurrentScore(), application.currentScore())
                    || !Objects.equals(entity.getCurrentPdn(), application.currentPdn())
                    || !Objects.equals(entity.getCurrentRate(), application.currentRate())
                    || !Objects.equals(entity.getMonthlyPayment(), application.monthlyPayment())) {
                entity.updateScoring(
                        application.currentScore(),
                        application.currentPdn(),
                        application.currentRate(),
                        application.monthlyPayment(),
                        application.updatedAt());
            }
            if (application.decisionMode() != null && entity.getDecisionMode() != application.decisionMode()) {
                entity.changeDecisionMode(application.decisionMode(), application.updatedAt());
            }
        }
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public boolean hasIssuedSince(long clientId, OffsetDateTime since) {
        return repository.existsByClientIdAndStatusAndUpdatedAtGreaterThanEqual(
                clientId, ApplicationStatus.ISSUED, since);
    }

    @Override
    public boolean hasRejectedSince(long clientId, OffsetDateTime since) {
        return repository.existsByClientIdAndStatusAndUpdatedAtGreaterThanEqual(
                clientId, ApplicationStatus.REJECTED, since);
    }

    @Override
    public ApplicationRows find(ApplicationSearchCriteria criteria) {
        Specification<CreditApplicationEntity> spec = (root, query, builder) -> builder.conjunction();
        if (criteria.clientOnly()) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("clientId"), criteria.clientId()));
        }
        if (criteria.excludeDraft()) {
            spec = spec.and((root, query, builder) -> builder.notEqual(root.get("status"), ApplicationStatus.DRAFT));
        }
        if (criteria.onlyExceptions()) {
            spec = spec.and((root, query, builder) -> root.get("status").in(EXCEPTIONS));
        }
        if (!criteria.statuses().isEmpty()) {
            spec = spec.and((root, query, builder) -> root.get("status").in(criteria.statuses()));
        }
        if (criteria.createdFrom() != null) {
            spec = spec.and((root, query, builder) ->
                    builder.greaterThanOrEqualTo(root.get("createdAt"), criteria.createdFrom()));
        }
        if (criteria.createdTo() != null) {
            spec = spec.and((root, query, builder) -> builder.lessThan(root.get("createdAt"), criteria.createdTo()));
        }
        if (criteria.clientIds() != null) {
            spec = spec.and((root, query, builder) -> root.get("clientId").in(criteria.clientIds()));
        }
        if (criteria.decisionMode() != null) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("decisionMode"), criteria.decisionMode()));
        }

        Sort.Direction direction = criteria.sort().ascending() ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(
                criteria.page(),
                criteria.size(),
                Sort.by(direction, criteria.sort().property()));
        Page<CreditApplicationEntity> result = repository.findAll(spec, pageable);
        List<CreditApplication> content =
                result.getContent().stream().map(mapper::toDomain).toList();
        return new ApplicationRows(
                content, criteria.page(), criteria.size(), result.getTotalElements(), result.getTotalPages());
    }
}
