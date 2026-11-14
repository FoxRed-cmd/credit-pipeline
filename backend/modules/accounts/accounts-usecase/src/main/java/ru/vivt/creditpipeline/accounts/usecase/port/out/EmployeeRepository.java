package ru.vivt.creditpipeline.accounts.usecase.port.out;

import java.util.List;
import java.util.Optional;
import ru.vivt.creditpipeline.accounts.domain.model.Employee;

/** Исходящий порт профилей сотрудников. */
public interface EmployeeRepository {

    Optional<Employee> findByUserId(Long userId);

    /** Идентификаторы учётных записей всех специалистов. */
    List<Long> findUserIds();
}
