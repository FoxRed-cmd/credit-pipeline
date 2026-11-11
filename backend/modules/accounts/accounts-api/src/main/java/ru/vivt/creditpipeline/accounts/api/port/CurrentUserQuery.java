package ru.vivt.creditpipeline.accounts.api.port;

import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;

/** Порт сценариев, которым нужен текущий пользователь. Реализуется модулем учётных записей. */
public interface CurrentUserQuery {

    CurrentUser requireCurrentUser();
}
