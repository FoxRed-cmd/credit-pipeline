package ru.vivt.creditpipeline.accounts.api.error;

/**
 * Ссылка уже использована: подтверждение одноразовое. API отвечает
 * {@code 410 /errors/email-change-token-used}; повторный переход не меняет адрес второй раз.
 */
public class EmailChangeTokenUsedException extends RuntimeException {

    public EmailChangeTokenUsedException() {
        super("Ссылка уже использована. Если почта не изменилась, запросите смену ещё раз");
    }
}
