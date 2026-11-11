package ru.vivt.creditpipeline.core.adapter.out.persistence.adapter;

import java.util.Optional;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.core.adapter.out.persistence.mapper.EmployeePersistenceMapper;
import ru.vivt.creditpipeline.core.adapter.out.persistence.repository.EmployeeJpaRepository;
import ru.vivt.creditpipeline.core.application.port.out.EmployeeRepository;
import ru.vivt.creditpipeline.core.domain.model.Employee;

@Component
public class EmployeePersistenceAdapter implements EmployeeRepository {

    private final EmployeeJpaRepository repository;
    private final EmployeePersistenceMapper mapper;

    public EmployeePersistenceAdapter(EmployeeJpaRepository repository, EmployeePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<Employee> findByUserId(Long userId) {
        return repository.findByUserId(userId).map(mapper::toDomain);
    }
}
