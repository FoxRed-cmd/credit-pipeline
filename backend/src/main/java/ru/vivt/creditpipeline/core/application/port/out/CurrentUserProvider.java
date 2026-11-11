package ru.vivt.creditpipeline.core.application.port.out;

import ru.vivt.creditpipeline.core.application.result.AuthenticatedUser;

/** Порт идентичности: кто выполняет текущий запрос. */
public interface CurrentUserProvider {

    AuthenticatedUser read();
}
