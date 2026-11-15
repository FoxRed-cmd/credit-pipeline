package ru.vivt.creditpipeline.applications.adapter.persistence;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.adapter.persistence.entity.BorrowerProfileEntity;
import ru.vivt.creditpipeline.applications.adapter.persistence.mapper.BorrowerProfilePersistenceMapper;
import ru.vivt.creditpipeline.applications.adapter.persistence.repository.BorrowerProfileJpaRepository;
import ru.vivt.creditpipeline.applications.adapter.persistence.repository.CreditApplicationJpaRepository;
import ru.vivt.creditpipeline.applications.domain.model.BorrowerProfile;
import ru.vivt.creditpipeline.applications.usecase.port.out.BorrowerProfileRepository;

@Component
class BorrowerProfilePersistenceAdapter implements BorrowerProfileRepository {

    private final BorrowerProfileJpaRepository repository;
    private final CreditApplicationJpaRepository applications;
    private final BorrowerProfilePersistenceMapper mapper;

    BorrowerProfilePersistenceAdapter(
            BorrowerProfileJpaRepository repository,
            CreditApplicationJpaRepository applications,
            BorrowerProfilePersistenceMapper mapper) {
        this.repository = repository;
        this.applications = applications;
        this.mapper = mapper;
    }

    @Override
    public Optional<BorrowerProfile> findByApplicationId(long applicationId) {
        return repository.findByApplicationId(applicationId).map(mapper::toDomain);
    }

    @Override
    public Set<Long> findApplicationIdsWithProfile(Collection<Long> applicationIds) {
        return applicationIds.isEmpty() ? Set.of() : repository.findApplicationIdsWithProfile(applicationIds);
    }

    @Override
    public BorrowerProfile save(BorrowerProfile profile) {
        BorrowerProfileEntity entity = profile.id() == null
                ? new BorrowerProfileEntity(
                        applications.getReferenceById(profile.applicationId()),
                        profile.monthlyIncome(),
                        profile.incomeConfirmation(),
                        profile.employmentType(),
                        profile.employmentStartDate(),
                        profile.existingMonthlyPayments(),
                        profile.createdAt())
                : repository.findById(profile.id()).orElseThrow();
        entity.update(
                profile.monthlyIncome(),
                profile.incomeConfirmation(),
                profile.employmentType(),
                profile.employmentStartDate(),
                profile.existingMonthlyPayments());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }
}
