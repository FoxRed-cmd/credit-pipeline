package ru.vivt.creditpipeline.accounts.usecase.port.in;

import ru.vivt.creditpipeline.accounts.usecase.result.AdminUserPage;

/** Входной порт админки: справочник учётных записей с поиском и пагинацией. */
public interface ListUsers {

    AdminUserPage list(String search, int page, int size);
}
