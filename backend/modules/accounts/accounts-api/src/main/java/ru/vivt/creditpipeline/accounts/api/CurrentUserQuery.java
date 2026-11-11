package ru.vivt.creditpipeline.accounts.api;

/** Порт сценариев, которым нужен текущий пользователь. Реализуется модулем учётных записей. */
public interface CurrentUserQuery {

    CurrentUser requireCurrentUser();
}
