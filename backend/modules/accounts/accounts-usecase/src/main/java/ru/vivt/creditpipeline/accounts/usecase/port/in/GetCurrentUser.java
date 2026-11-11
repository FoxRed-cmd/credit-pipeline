package ru.vivt.creditpipeline.accounts.usecase.port.in;

import ru.vivt.creditpipeline.accounts.usecase.result.AccountView;

/** Входной порт сценария «кто я»: учётная запись и профиль сотрудника. */
public interface GetCurrentUser {

    AccountView currentUser();
}
