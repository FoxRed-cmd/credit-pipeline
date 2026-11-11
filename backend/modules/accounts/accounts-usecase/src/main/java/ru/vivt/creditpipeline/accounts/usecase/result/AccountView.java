package ru.vivt.creditpipeline.accounts.usecase.result;

import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.domain.model.Employee;

/**
 * «Кто я» со стороны учётных записей: учётка и профиль сотрудника. Профиль клиента
 * добавляет web-адаптер через {@code clients-api}, чтобы не появился цикл accounts ↔ clients.
 */
public record AccountView(CurrentUser user, Employee employee) {}
