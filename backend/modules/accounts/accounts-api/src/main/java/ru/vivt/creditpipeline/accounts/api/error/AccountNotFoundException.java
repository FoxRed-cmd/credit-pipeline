package ru.vivt.creditpipeline.accounts.api.error;

/** Учётной записи нет ни в локальном профиле, ни в Keycloak. API отвечает {@code 404 /errors/not-found}. */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException() {
        super("Учётная запись не найдена");
    }
}
