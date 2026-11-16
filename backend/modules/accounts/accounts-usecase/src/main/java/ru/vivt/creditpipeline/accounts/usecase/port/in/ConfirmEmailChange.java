package ru.vivt.creditpipeline.accounts.usecase.port.in;

import ru.vivt.creditpipeline.accounts.usecase.result.EmailChangeConfirmation;

/**
 * Подтверждение нового адреса по токену из письма. Вызывается без входа в систему:
 * ссылка и есть доказательство владения адресом.
 */
public interface ConfirmEmailChange {

    EmailChangeConfirmation confirm(String token);
}
