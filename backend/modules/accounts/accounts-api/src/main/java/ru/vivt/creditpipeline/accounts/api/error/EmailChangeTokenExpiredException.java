package ru.vivt.creditpipeline.accounts.api.error;

/**
 * Срок действия ссылки из письма истёк. API отвечает
 * {@code 410 /errors/email-change-token-expired}: адрес не изменился, нужен новый запрос.
 */
public class EmailChangeTokenExpiredException extends RuntimeException {

    public EmailChangeTokenExpiredException() {
        super("Срок действия ссылки истёк. Запросите смену почты ещё раз");
    }
}
