package ru.vivt.creditpipeline.core.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.core.application.port.in.GetCurrentUserUseCase;
import ru.vivt.creditpipeline.core.application.port.out.ClientRepository;
import ru.vivt.creditpipeline.core.application.port.out.EmployeeRepository;
import ru.vivt.creditpipeline.core.application.result.CurrentUser;
import ru.vivt.creditpipeline.core.application.result.MeView;
import ru.vivt.creditpipeline.core.domain.model.Client;
import ru.vivt.creditpipeline.core.domain.model.Employee;
import ru.vivt.creditpipeline.core.domain.model.Role;

@Service
@Transactional
public class GetCurrentUserService implements GetCurrentUserUseCase {

    private final CurrentUserService currentUserService;
    private final ClientRepository clients;
    private final EmployeeRepository employees;

    public GetCurrentUserService(
            CurrentUserService currentUserService, ClientRepository clients, EmployeeRepository employees) {
        this.currentUserService = currentUserService;
        this.clients = clients;
        this.employees = employees;
    }

    @Override
    public MeView currentUser() {
        CurrentUser account = currentUserService.requireCurrentUser();
        Client client = account.role() == Role.CLIENT
                ? clients.findByUserId(account.id()).orElse(null)
                : null;
        Employee employee = account.role() == Role.CLIENT
                ? null
                : employees.findByUserId(account.id()).orElse(null);
        return new MeView(account, client, employee);
    }
}
