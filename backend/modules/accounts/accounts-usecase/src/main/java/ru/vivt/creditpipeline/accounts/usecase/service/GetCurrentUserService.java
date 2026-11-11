package ru.vivt.creditpipeline.accounts.usecase.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.domain.model.Employee;
import ru.vivt.creditpipeline.accounts.usecase.port.in.GetCurrentUser;
import ru.vivt.creditpipeline.accounts.usecase.port.out.EmployeeRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.AccountView;

@Service
@Transactional
public class GetCurrentUserService implements GetCurrentUser {

    private final CurrentUserQuery currentUserQuery;
    private final EmployeeRepository employees;

    public GetCurrentUserService(CurrentUserQuery currentUserQuery, EmployeeRepository employees) {
        this.currentUserQuery = currentUserQuery;
        this.employees = employees;
    }

    @Override
    public AccountView currentUser() {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        Employee employee = account.role() == Role.CLIENT
                ? null
                : employees.findByUserId(account.id()).orElse(null);
        return new AccountView(account, employee);
    }
}
