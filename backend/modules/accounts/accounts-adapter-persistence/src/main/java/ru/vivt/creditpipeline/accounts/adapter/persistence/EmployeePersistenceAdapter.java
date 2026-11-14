package ru.vivt.creditpipeline.accounts.adapter.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.accounts.adapter.persistence.mapper.EmployeePersistenceMapper;
import ru.vivt.creditpipeline.accounts.adapter.persistence.repository.EmployeeJpaRepository;
import ru.vivt.creditpipeline.accounts.domain.model.Employee;
import ru.vivt.creditpipeline.accounts.usecase.port.out.EmployeeRepository;

@Component
class EmployeePersistenceAdapter implements EmployeeRepository {

    private final EmployeeJpaRepository repository;
    private final EmployeePersistenceMapper mapper;

    EmployeePersistenceAdapter(EmployeeJpaRepository repository, EmployeePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<Employee> findByUserId(Long userId) {
        return repository.findByUserId(userId).map(mapper::toDomain);
    }

    @Override
    public List<Long> findUserIds() {
        return repository.findAllUserIds();
    }
}
