package ru.vivt.creditpipeline.core.application.port.out;

import java.util.Optional;
import ru.vivt.creditpipeline.core.domain.model.Employee;

/** Исходящий порт профилей сотрудников. */
public interface EmployeeRepository {

    Optional<Employee> findByUserId(Long userId);
}
