package ru.vivt.creditpipeline.accounts.usecase.port.out;

import ru.vivt.creditpipeline.accounts.usecase.result.AuthenticatedUser;

/** Порт идентичности: кто выполняет текущий запрос. */
public interface CurrentUserProvider {

    AuthenticatedUser read();
}
