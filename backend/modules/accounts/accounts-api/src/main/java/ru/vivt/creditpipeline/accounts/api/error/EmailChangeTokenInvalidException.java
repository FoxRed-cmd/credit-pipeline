package ru.vivt.creditpipeline.accounts.api.error;

/**
 * Токен из письма неизвестен: ссылку уже заменили новым запросом или её никогда не выписывали.
 * API отвечает {@code 400 /errors/email-change-token-invalid}, а не 500.
 */
public class EmailChangeTokenInvalidException extends RuntimeException {

    public EmailChangeTokenInvalidException() {
        super("Ссылка недействительна. Запросите смену почты ещё раз");
    }
}
