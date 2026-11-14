package ru.vivt.creditpipeline.accounts.usecase.service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.domain.model.Employee;
import ru.vivt.creditpipeline.accounts.usecase.port.in.GetCurrentUser;
import ru.vivt.creditpipeline.accounts.usecase.port.out.EmployeeRepository;
import ru.vivt.creditpipeline.accounts.usecase.result.AccountView;
import ru.vivt.creditpipeline.audit.api.model.AuditAction;
import ru.vivt.creditpipeline.audit.api.model.AuditEntry;
import ru.vivt.creditpipeline.audit.api.port.AuditRecorder;

@Service
@Transactional
public class GetCurrentUserService implements GetCurrentUser {

    private final CurrentUserQuery currentUserQuery;
    private final EmployeeRepository employees;
    private final AuditRecorder audit;
    private final ConcurrentMap<Long, Instant> auditedLogins = new ConcurrentHashMap<>();

    public GetCurrentUserService(CurrentUserQuery currentUserQuery, EmployeeRepository employees, AuditRecorder audit) {
        this.currentUserQuery = currentUserQuery;
        this.employees = employees;
        this.audit = audit;
    }

    @Override
    public AccountView currentUser() {
        CurrentUser account = currentUserQuery.requireCurrentUser();
        auditLogin(account);
        Employee employee = account.role() == Role.CLIENT
                ? null
                : employees.findByUserId(account.id()).orElse(null);
        return new AccountView(account, employee);
    }

    /**
     * SPA зовёт /me при старте и смене страниц, поэтому LOGIN пишется один раз на сессию
     * аутентификации: сессию определяет {@code auth_time} токена, а не каждый запрос.
     */
    private void auditLogin(CurrentUser account) {
        Instant authenticatedAt = account.authenticatedAt();
        if (authenticatedAt == null) {
            if (auditedLogins.putIfAbsent(account.id(), Instant.EPOCH) == null) {
                recordLogin(account);
            }
            return;
        }
        AtomicBoolean fresh = new AtomicBoolean(false);
        auditedLogins.compute(account.id(), (id, previous) -> {
            if (previous == null || authenticatedAt.isAfter(previous)) {
                fresh.set(true);
                return authenticatedAt;
            }
            return previous;
        });
        if (fresh.get()) {
            recordLogin(account);
        }
    }

    private void recordLogin(CurrentUser account) {
        audit.record(new AuditEntry(
                account.id(), AuditAction.LOGIN, "User", account.id(), Map.of("email", account.email())));
    }
}
