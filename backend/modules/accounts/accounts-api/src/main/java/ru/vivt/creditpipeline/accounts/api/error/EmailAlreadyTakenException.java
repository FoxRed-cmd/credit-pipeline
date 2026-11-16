package ru.vivt.creditpipeline.accounts.api.error;

/**
 * Новый адрес почты уже занят другой учётной записью — в зеркале {@code accounts.users} или
 * в Keycloak. API отвечает {@code 409 /errors/email-already-taken}: это конфликт адреса,
 * а не ошибка формата поля.
 */
public class EmailAlreadyTakenException extends RuntimeException {

    public EmailAlreadyTakenException() {
        super("Этот адрес почты уже занят");
    }
}
