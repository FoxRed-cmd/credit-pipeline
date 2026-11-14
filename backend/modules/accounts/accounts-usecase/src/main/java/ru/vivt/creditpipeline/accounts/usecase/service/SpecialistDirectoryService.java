package ru.vivt.creditpipeline.accounts.usecase.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.port.SpecialistDirectory;
import ru.vivt.creditpipeline.accounts.usecase.port.out.EmployeeRepository;

/** Специалисты — пользователи с профилем сотрудника ({@code accounts.employees}). */
@Service
@Transactional(readOnly = true)
public class SpecialistDirectoryService implements SpecialistDirectory {

    private final EmployeeRepository employees;

    public SpecialistDirectoryService(EmployeeRepository employees) {
        this.employees = employees;
    }

    @Override
    public List<Long> findUserIds() {
        return employees.findUserIds();
    }
}
